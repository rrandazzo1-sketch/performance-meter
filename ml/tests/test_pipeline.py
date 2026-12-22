import numpy as np

from pm_ml import FEATURES, BOUNDS
from pm_ml.synth import generate_panel


def test_panel_within_bounds_and_benchmarks():
    df = generate_panel(n_companies=120, n_years=8, seed=1)
    for f in FEATURES:
        lo, hi = BOUNDS[f]
        assert df[f].between(lo, hi).all(), f
    # benchmark tesi: EBITDA margin medio fra generalisti (10-15%) e premium (>20%)
    assert 0.10 < df["ebitda_margin_next"].mean() < 0.25
    premium = df[df.premium == 1]["ebitda_margin_next"].mean()
    generalist = df[df.premium == 0]["ebitda_margin_next"].mean()
    assert premium > generalist


def test_j_curve_investment_effect():
    """Gli investimenti digitali riducono il margine a breve e lo aumentano con un anno di ritardo."""
    df = generate_panel(n_companies=600, n_years=8, seed=3)
    X = np.column_stack([np.ones(len(df)), df["digital_investment_intensity"], df["digital_investment_intensity_lag1"],
                         df["ebitda_margin"]])
    beta, *_ = np.linalg.lstsq(X, df["ebitda_margin_next"].to_numpy(), rcond=None)
    assert beta[1] < 0 < beta[2]


def test_causal_direction_l_and_g_to_process():
    df = generate_panel(n_companies=300, n_years=6, seed=5)
    assert np.corrcoef(df["systems_integration"], df["scrap_rate"])[0, 1] < 0
    assert np.corrcoef(df["digital_workflow"], df["order_to_delivery_days"])[0, 1] < 0


def test_monotone_models_respect_strategy_map():
    """Più adozione/qualità/OEE non può peggiorare il margine previsto; più scrap non può migliorarlo."""
    from pm_ml.train import SignConstrainedLinear, check_monotone, hgb, monotone_signs

    df = generate_panel(n_companies=150, n_years=6, seed=9)
    X = df[FEATURES].to_numpy(dtype=float)
    for target in ("ebitda_margin_next", "ros_next", "revenue_growth_next"):
        y = df[target].to_numpy()
        signs = monotone_signs(target)
        assert signs[FEATURES.index("crm_adoption")] == 1
        assert signs[FEATURES.index("scrap_rate")] == -1
        lin = SignConstrainedLinear(signs).fit(X, y)
        assert check_monotone(lin, X, signs) == 0
        tree = hgb(signs).set_params(max_iter=60).fit(X, y)
        assert check_monotone(tree, X, signs) == 0
