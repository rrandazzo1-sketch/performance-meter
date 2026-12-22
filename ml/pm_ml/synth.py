"""Generatore di un panel sintetico multi-azienda coerente con la Digital BSC della tesi.

Principi (dalla tesi):
- catena causale L&G -> Processi -> Cliente -> Finanza (sez. 2.4.5, 4.9) -> archi in causal_map.json;
- gli investimenti digitali pesano subito sui margini e rendono con 18-36 mesi di ritardo (J-curve, sez. 1.3, 2.4.5);
- senza data governance gli investimenti rendono poco (Wolniak & Grebski 2024, sez. 2.4.4) -> effetto soglia su data_quality;
- benchmark: EBITDA margin generalisti 10-15%, premium >20% (sez. 2.2.7); DSO 30-180 gg; scrap 5-20%.

I coefficienti finanziari sono SCELTE DI DESIGN (la tesi non li specifica): servono a produrre
dati plausibili per addestrare un modello di panel, che poi va ricalibrato sui dati reali dei tenant.
"""
from __future__ import annotations

import argparse

import numpy as np
import pandas as pd

from . import BOUNDS, CAUSAL_MAP, FEATURES, ML_ROOT

EDGES = CAUSAL_MAP["edges"]
ORDER = CAUSAL_MAP["topological_order"]
_PARENTS: dict[str, list[dict]] = {}
for e in EDGES:
    _PARENTS.setdefault(e["to"], []).append(e)


def _clip(name: str, v):
    lo, hi = BOUNDS[name]
    return np.clip(v, lo, hi)


def _company_params(rng: np.random.Generator) -> dict:
    premium = rng.random() < 0.45
    return {
        "premium": premium,
        "base_margin": rng.normal(0.20, 0.03) if premium else rng.normal(0.125, 0.025),
        "da_ratio": rng.uniform(0.035, 0.085),           # ammortamenti / ricavi
        "inv_mu": rng.uniform(0.0, 0.035),               # propensione a investire in digitale
        "dso": rng.uniform(50, 180),
        # livelli base dei nodi (valore quando i genitori sono al pivot)
        "base": {
            "digital_training_hours": rng.uniform(1, 14),
            "digital_competency": rng.uniform(2.0, 3.8),
            "systems_integration": rng.uniform(0.15, 0.7),
            "data_quality": rng.uniform(0.55, 0.85),
            "bi_adoption": rng.uniform(0.1, 0.6),
            "crm_adoption": rng.uniform(0.2, 0.7),
            "digital_workflow": rng.uniform(0.05, 0.5),
            "scrap_rate": rng.uniform(0.05, 0.18),
            "order_to_delivery_days": rng.uniform(10, 26),
            "oee": rng.uniform(0.5, 0.75),
            "csat": rng.uniform(3.9, 4.8),
            "retention_rate": rng.uniform(0.72, 0.93),
            "dso_days": 0.0,  # gestito da params["dso"]
            "digital_revenue_share": rng.uniform(0.0, 0.08),
        },
        "noise": rng.uniform(0.6, 1.4),
    }


# effetto dell'investimento digitale (anno precedente) sulla deriva dei livelli base dei nodi "radice"
_INV_DRIFT = {
    "systems_integration": 2.0,     # 2% dei ricavi investiti -> +0.04/anno
    "digital_competency": 6.0,      # -> +0.12 punti/anno
    "digital_revenue_share": 1.2,   # e-commerce/web-to-print -> +2.4 pp/anno
    "digital_training_hours": 80.0,
}
_NODE_NOISE = {
    "digital_training_hours": 1.5, "digital_competency": 0.08, "systems_integration": 0.02,
    "data_quality": 0.02, "bi_adoption": 0.04, "crm_adoption": 0.04, "digital_workflow": 0.03,
    "scrap_rate": 0.008, "order_to_delivery_days": 1.2, "oee": 0.02, "csat": 0.06,
    "retention_rate": 0.02, "dso_days": 6.0, "digital_revenue_share": 0.006,
}


def _node_values(params: dict, base: dict, rng: np.random.Generator) -> dict:
    """Calcola i nodi della strategy map in ordine topologico: base + sum coef*(genitore - pivot) + rumore."""
    x: dict[str, float] = {}
    k = params["noise"]
    for node in ORDER:
        b = params["dso"] if node == "dso_days" else base[node]
        v = b + sum(e["coef"] * (x[e["from"]] - e["pivot_from"]) for e in _PARENTS.get(node, []) if e["from"] in x)
        v += rng.normal(0, _NODE_NOISE[node] * k)
        x[node] = float(_clip(node, v))
    return x


def generate_panel(n_companies: int = 800, n_years: int = 10, burn_in: int = 2, seed: int = 42) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    market = rng.normal(0.03, 0.04, size=n_years + 2)  # shock di mercato comune per anno
    rows = []
    for cid in range(n_companies):
        p = _company_params(rng)
        base = dict(p["base"])
        inv = [max(0.0, rng.normal(p["inv_mu"], 0.008)) for _ in range(n_years + 2)]
        ebitda = p["base_margin"] + rng.normal(0, 0.02)
        growth = rng.normal(0.03, 0.05)
        for t in range(1, n_years + 1):
            # deriva dei livelli base guidata dagli investimenti dell'anno precedente
            for node, g in _INV_DRIFT.items():
                base[node] = float(_clip(node, base[node] + g * inv[t - 1] - (0.003 if node != "digital_training_hours" else 0)))
            x = _node_values(p, base, rng)
            inv_t, inv_l1 = inv[t], inv[t - 1]
            mkt_next = float(np.clip(market[t + 1] + rng.normal(0, 0.02), -0.3, 0.3))

            # --- esiti a 12 mesi (target) ---
            dq_gate = 1.0 if x["data_quality"] >= 0.65 else 0.4   # effetto soglia data governance
            operating = (
                p["base_margin"]
                + 0.25 * (x["oee"] - 0.65)
                - 0.50 * (x["scrap_rate"] - 0.10)
                + 0.03 * (x["data_quality"] - 0.70)
                + 0.02 * (x["bi_adoption"] - 0.40)
                + 0.06 * (x["retention_rate"] - 0.85)
                + 0.03 * (x["csat"] - 4.3)
                + 0.05 * x["digital_revenue_share"]
            )
            ebitda_next = (
                0.45 * ebitda + 0.55 * operating
                - 0.40 * inv_t                 # costo implementativo a breve
                + 0.90 * inv_l1 * dq_gate      # beneficio ritardato (J-curve)
                + 0.15 * mkt_next
                + rng.normal(0, 0.012 * p["noise"])
            )
            ros_next = ebitda_next - p["da_ratio"] - 0.25 * (inv_t + inv_l1) + rng.normal(0, 0.006)
            growth_next = (
                mkt_next
                + 0.20 * growth
                + 0.35 * (x["retention_rate"] - 0.85)
                + 0.04 * (x["csat"] - 4.3)
                + 0.30 * x["digital_revenue_share"]
                + 0.50 * inv_l1 * dq_gate
                + (0.01 if p["premium"] else 0.0)
                + rng.normal(0, 0.03 * p["noise"])
            )
            if t > burn_in:
                rows.append({
                    "company_id": cid, "year": t, "premium": int(p["premium"]), **x,
                    "digital_investment_intensity": inv_t, "digital_investment_intensity_lag1": inv_l1,
                    "ebitda_margin": ebitda, "revenue_growth": growth, "market_growth": mkt_next,
                    "ebitda_margin_next": ebitda_next, "ros_next": ros_next, "revenue_growth_next": growth_next,
                })
            ebitda, growth = ebitda_next, growth_next
    df = pd.DataFrame(rows)
    for f in FEATURES:
        df[f] = _clip(f, df[f])
    return df


def main() -> None:
    ap = argparse.ArgumentParser(description="Genera il panel sintetico")
    ap.add_argument("--companies", type=int, default=800)
    ap.add_argument("--years", type=int, default=10)
    ap.add_argument("--seed", type=int, default=42)
    a = ap.parse_args()
    df = generate_panel(a.companies, a.years, seed=a.seed)
    out = ML_ROOT / "data" / "synthetic_panel.csv"
    df.to_csv(out, index=False)
    print(f"{len(df)} righe, {df.company_id.nunique()} aziende -> {out}")
    print(df[["ebitda_margin_next", "ros_next", "revenue_growth_next"]].describe().round(3))


if __name__ == "__main__":
    main()
