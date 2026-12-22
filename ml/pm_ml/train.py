"""Training, validazione ed export ONNX dei modelli predittivi.

Per ogni target (EBITDA margin, ROS, crescita ricavi a 12 mesi):
- modello puntuale con VINCOLI DI MONOTONIA derivati dalla strategy map della tesi, scelto sul set di
  calibrazione fra HistGradientBoosting monotono e regressione lineare a segni vincolati;
- intervallo P10-P90: HistGradientBoosting quantilici (stessi vincoli) + Conformalized Quantile Regression;
- baseline di confronto: persistenza (valore attuale).
I vincoli impediscono che correlazioni spurie fra leve (nel panel le leve digitali crescono insieme)
producano effetti controintuitivi nel What-If, es. "più adozione CRM → margine più basso".
Validazione: split per azienda (GroupShuffleSplit, nessuna azienda in comune train/test)
e holdout temporale (ultimo anno del panel). Output: models/*.onnx + models/model_card.json.
"""
from __future__ import annotations

import json
from datetime import datetime, timezone

import numpy as np
import onnxruntime as ort
import pandas as pd
from skl2onnx import to_onnx
from sklearn.ensemble import HistGradientBoostingRegressor
from sklearn.linear_model import LinearRegression
from sklearn.metrics import mean_absolute_error, mean_squared_error, r2_score
from sklearn.model_selection import GroupShuffleSplit

from . import CAUSAL_MAP, FEATURES, ML_ROOT, TARGETS
from .synth import generate_panel

MODELS_DIR = ML_ROOT / "models"
HGB_PARAMS = dict(max_iter=400, max_depth=4, learning_rate=0.05, min_samples_leaf=30, l2_regularization=1.0, random_state=7)

# Direzione "buona" di ogni driver (strategy map della tesi): +1 = più alto non può peggiorare il target,
# -1 = più alto non può migliorarlo, 0 = nessun vincolo.
GOOD_DIRECTION = {
    "digital_competency": 1, "digital_training_hours": 1, "bi_adoption": 1, "crm_adoption": 1,
    "data_quality": 1, "systems_integration": 1, "digital_workflow": 1,
    "scrap_rate": -1, "oee": 1, "order_to_delivery_days": -1,
    "csat": 1, "retention_rate": 1, "digital_revenue_share": 1,
    "digital_investment_intensity_lag1": 1, "dso_days": -1, "market_growth": 1,
}
# eccezioni per target: costo a breve dell'investimento (J-curve) e inerzia dei livelli correnti
TARGET_DIRECTION = {
    "ebitda_margin_next": {"digital_investment_intensity": -1, "ebitda_margin": 1},
    "ros_next": {"digital_investment_intensity": -1, "ebitda_margin": 1},
    "revenue_growth_next": {"revenue_growth": 1},
}


def monotone_signs(target: str) -> np.ndarray:
    d = {**GOOD_DIRECTION, **TARGET_DIRECTION.get(target, {})}
    return np.array([d.get(f, 0) for f in FEATURES], dtype=int)


def hgb(signs: np.ndarray, **kw) -> HistGradientBoostingRegressor:
    return HistGradientBoostingRegressor(monotonic_cst=signs.tolist(), **HGB_PARAMS, **kw)


class SignConstrainedLinear:
    """Regressione lineare con coefficienti del segno prescritto (0 = feature esclusa).
    Produce un LinearRegression standard, quindi esportabile in ONNX."""

    def __init__(self, signs: np.ndarray):
        self.signs = signs

    def fit(self, X, y):
        lr = LinearRegression(positive=True).fit(X * self.signs, y)
        out = LinearRegression()
        out.coef_ = lr.coef_ * self.signs
        out.intercept_ = lr.intercept_
        out.n_features_in_ = X.shape[1]
        self.model_ = out
        return out


def check_monotone(model, X: np.ndarray, signs: np.ndarray, n: int = 300, seed: int = 0) -> int:
    """Conta le violazioni di monotonia: per ogni feature vincolata aumenta il valore e verifica la direzione."""
    rng = np.random.default_rng(seed)
    rows = X[rng.choice(len(X), size=min(n, len(X)), replace=False)]
    violations = 0
    for j, sgn in enumerate(signs):
        if sgn == 0:
            continue
        lo, hi = np.percentile(X[:, j], [2, 98])
        a, b = rows.copy(), rows.copy()
        a[:, j], b[:, j] = lo, hi
        diff = (model.predict(b) - model.predict(a)) * sgn
        violations += int(np.sum(diff < -1e-9))
    return violations


def _metrics(y, p) -> dict:
    return {
        "mae": float(mean_absolute_error(y, p)),
        "rmse": float(np.sqrt(mean_squared_error(y, p))),
        "r2": float(r2_score(y, p)),
    }


def _persistence(df: pd.DataFrame, target: str) -> np.ndarray:
    if target == "ebitda_margin_next":
        return df["ebitda_margin"].to_numpy()
    if target == "ros_next":
        return (df["ebitda_margin"] - 0.06).to_numpy()  # ammortamenti medi di settore
    return df["revenue_growth"].to_numpy()


def _export(model, name: str, n_features: int) -> str:
    onx = to_onnx(model, np.zeros((1, n_features), dtype=np.float32), target_opset=17)
    path = MODELS_DIR / f"{name}.onnx"
    path.write_bytes(onx.SerializeToString())
    return path.name


def _onnx_predict(path, X: np.ndarray) -> np.ndarray:
    sess = ort.InferenceSession(str(path), providers=["CPUExecutionProvider"])
    return sess.run(None, {sess.get_inputs()[0].name: X.astype(np.float32)})[0].ravel()


def train(df: pd.DataFrame | None = None) -> dict:
    MODELS_DIR.mkdir(exist_ok=True)
    if df is None:
        df = generate_panel()
    X = df[FEATURES].to_numpy(dtype=np.float64)
    gss = GroupShuffleSplit(n_splits=1, test_size=0.2, random_state=11)
    tr, te = next(gss.split(X, groups=df["company_id"]))
    last_year = df["year"].max()
    temporal_te = (df["year"] == last_year).to_numpy()

    card = {
        "model_version": datetime.now(timezone.utc).strftime("%Y%m%d%H%M%S"),
        "created_at": datetime.now(timezone.utc).isoformat(),
        "algorithm": "modello puntuale con vincoli di monotonia dalla strategy map, scelto per target fra HistGradientBoosting monotono e lineare a segni vincolati (validazione per azienda); intervallo P10-P90 con HGB quantilici monotoni + CQR; export ONNX",
        "training_data": "panel sintetico (ml/pm_ml/synth.py) calibrato sui benchmark della tesi — NON dati reali",
        "causal_map_version": CAUSAL_MAP["version"],
        "features": FEATURES,
        "feature_groups": {f["name"]: f["group"] for f in CAUSAL_MAP["features"]},
        "group_labels": CAUSAL_MAP["groups"],
        "reference_profile": {f: float(df[f].median()) for f in FEATURES},
        "n_rows": int(len(df)), "n_companies": int(df["company_id"].nunique()),
        "targets": {},
    }

    # split interno del train: fit / calibrazione conformal (sempre per azienda)
    gss_cal = GroupShuffleSplit(n_splits=1, test_size=0.25, random_state=13)
    fit_i, cal_i = next(gss_cal.split(X[tr], groups=df["company_id"].to_numpy()[tr]))
    fit, cal = tr[fit_i], tr[cal_i]

    for target in TARGETS:
        y = df[target].to_numpy()
        signs = monotone_signs(target)
        candidates = {
            "hgb_mono": lambda: hgb(signs),
            "linear_mono": lambda: SignConstrainedLinear(signs),
        }

        def fit_model(kind, Xf, yf):
            m = candidates[kind]()
            out = m.fit(Xf, yf)
            return out  # SignConstrainedLinear.fit restituisce il LinearRegression esportabile

        # 1) selezione del modello puntuale sul set di calibrazione (mai sul test)
        cal_mae = {k: mean_absolute_error(y[cal], fit_model(k, X[fit], y[fit]).predict(X[cal])) for k in candidates}
        chosen = min(cal_mae, key=cal_mae.get)
        point = fit_model(chosen, X[tr], y[tr])
        violations = check_monotone(point, X[te], signs)

        # 2) intervallo P10-P90 con Conformalized Quantile Regression (Romano et al., 2019)
        lo = hgb(signs, loss="quantile", quantile=0.1).fit(X[fit], y[fit])
        hi = hgb(signs, loss="quantile", quantile=0.9).fit(X[fit], y[fit])
        scores = np.maximum(lo.predict(X[cal]) - y[cal], y[cal] - hi.predict(X[cal]))
        n = len(cal)
        q_cqr = float(np.quantile(scores, min(1.0, np.ceil((n + 1) * 0.8) / n)))

        p_te = point.predict(X[te])
        lo_te, hi_te = lo.predict(X[te]) - q_cqr, hi.predict(X[te]) + q_cqr
        coverage = float(np.mean((y[te] >= lo_te) & (y[te] <= hi_te)))
        raw_cov = float(np.mean((y[te] >= lo_te + q_cqr) & (y[te] <= hi_te - q_cqr)))

        # holdout temporale: ri-addestro su anni < ultimo, valuto sull'ultimo
        tmp = fit_model(chosen, X[~temporal_te], y[~temporal_te])

        files = {
            "point": _export(point, f"{target}", X.shape[1]),
            "p10": _export(lo, f"{target}_p10", X.shape[1]),
            "p90": _export(hi, f"{target}_p90", X.shape[1]),
        }
        onnx_pred = _onnx_predict(MODELS_DIR / files["point"], X[te])
        parity = float(np.max(np.abs(onnx_pred - p_te)))

        # importanza: variazione media della previsione spostando la feature fra 10° e 90° percentile
        importance = np.zeros(X.shape[1])
        base_rows = X[te][:300]
        for j in range(X.shape[1]):
            a, b = base_rows.copy(), base_rows.copy()
            a[:, j], b[:, j] = np.percentile(X[:, j], [10, 90])
            importance[j] = float(np.mean(np.abs(point.predict(b) - point.predict(a))))
        importance = importance / importance.sum() if importance.sum() > 0 else importance

        card["targets"][target] = {
            "files": files,
            "point_model": chosen,
            "model_selection_cal_mae": {k: float(v) for k, v in cal_mae.items()},
            "monotone_constraints": {f: int(v) for f, v in zip(FEATURES, signs) if v != 0},
            "monotonicity_violations": violations,
            "interval": {"method": "CQR", "nominal": 0.80, "conformal_offset": q_cqr},
            "metrics_group_holdout": {
                chosen: _metrics(y[te], p_te),
                "persistence": _metrics(y[te], _persistence(df.iloc[te], target)),
                "p10_p90_coverage_raw": raw_cov,
                "p10_p90_coverage_cqr": coverage,
            },
            "metrics_temporal_holdout": _metrics(y[temporal_te], tmp.predict(X[temporal_te])),
            "onnx_parity_max_abs_diff": parity,
            "feature_importance": dict(sorted(
                {f: float(v) for f, v in zip(FEATURES, importance)}.items(), key=lambda kv: -kv[1])),
        }
        m = card["targets"][target]["metrics_group_holdout"]
        print(f"{target:22s} scelto={chosen:5s} MAE={m[chosen]['mae']:.4f} R2={m[chosen]['r2']:.3f} | "
              f"Persist MAE={m['persistence']['mae']:.4f} | cov raw={raw_cov:.2f} -> CQR={coverage:.2f} | "
              f"ONNX diff={parity:.2e} | violazioni monotonia={violations}")

    (MODELS_DIR / "model_card.json").write_text(json.dumps(card, indent=2, ensure_ascii=False), encoding="utf-8")
    # copia della strategy map accanto ai modelli: il backend la legge da qui
    (MODELS_DIR / "causal_map.json").write_text(json.dumps(CAUSAL_MAP, indent=2, ensure_ascii=False), encoding="utf-8")
    return card


if __name__ == "__main__":
    train()
