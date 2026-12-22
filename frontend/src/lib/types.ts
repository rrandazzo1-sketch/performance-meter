// Contratti dell'API REST v1 (specchio di backend/.../api/dto/Dtos.java).

export type Perspective = "FINANCIAL" | "CUSTOMER" | "INTERNAL_PROCESS" | "LEARNING_GROWTH";
export type Direction = "HIGHER" | "LOWER";
export type KpiKind = "LEADING" | "LAGGING";
export type DataQuality = "MEASURED" | "REPORTED" | "ESTIMATED" | "PROSPECTIVE" | "IMPUTED";
export type Status = "GREEN" | "YELLOW" | "RED" | "NO_DATA" | "NO_TARGET";
export type Trend = "IMPROVING" | "WORSENING" | "STABLE";

export interface Company {
  id: number;
  name: string;
  sector: string | null;
  templateCode: string;
  marketGrowth: number;
  perspectiveWeights: Record<Perspective, number>;
  demo: boolean;
  createdAt: string;
}

export interface Template {
  code: string;
  name: string;
  sector: string;
  description: string;
  source: string;
  perspectiveWeights: Record<Perspective, number>;
  kpiCount: number;
}

export interface KpiDefinition {
  code: string;
  name: string;
  perspective: Perspective;
  unit: string;
  direction: Direction;
  kind: KpiKind;
  frequency: string;
  source: string;
  formula: string;
  thesisRef: string | null;
  feature: string | null;
  featureScale: number | null;
  auxiliary: boolean;
}

export interface KpiConfig {
  kpiCode: string;
  name: string;
  perspective: Perspective;
  unit: string;
  direction: Direction;
  active: boolean;
  target: number | null;
  targetMax: number | null;
  greenFrom: number;
  yellowFrom: number;
  weight: number;
  owner: string | null;
  note: string | null;
}

export interface KpiResult {
  code: string;
  name: string;
  perspective: Perspective;
  unit: string;
  direction: Direction;
  kind: KpiKind;
  value: number | null;
  period: string | null;
  quality: DataQuality | null;
  note: string | null;
  previousValue: number | null;
  previousPeriod: string | null;
  target: number | null;
  targetMax: number | null;
  achievement: number | null;
  status: Status;
  statusReason: string | null;
  trend: Trend | null;
  owner: string | null;
  formula: string;
  thesisRef: string | null;
}

export interface PerspectiveScore {
  perspective: Perspective;
  label: string;
  weight: number;
  score: number | null;
  statusCounts: Record<Status, number>;
  kpis: KpiResult[];
}

export interface Scorecard {
  companyId: number;
  companyName: string;
  asOf: string;
  overallScore: number | null;
  dataCoverage: number;
  statusCounts: Record<Status, number>;
  perspectives: PerspectiveScore[];
  availablePeriods: string[];
  scoringNote: string;
}

export interface HistoryPoint {
  period: string;
  value: number | null;
  quality: DataQuality | null;
  achievement: number | null;
  status: Status | null;
}

export interface KpiHistory {
  code: string;
  name: string;
  unit: string;
  target: number | null;
  points: HistoryPoint[];
}

export interface RowError {
  row: number;
  message: string;
}

export interface ImportReport {
  importId: number | null;
  status: "COMPLETED" | "PARTIAL" | "FAILED";
  rowsTotal: number;
  rowsOk: number;
  rowsError: number;
  errors: RowError[];
  dryRun: boolean;
}

export interface ImportSummary {
  id: number;
  filename: string;
  format: string;
  rowsTotal: number;
  rowsOk: number;
  rowsError: number;
  status: string;
  createdAt: string;
}

export interface FeatureValue {
  feature: string;
  label: string;
  group: string;
  perspective: string;
  kpiCode: string | null;
  unit: string | null;
  kpiValue: number | null;
  modelValue: number;
  valueInKpiUnits: number;
  minInKpiUnits: number;
  maxInKpiUnits: number;
  imputed: boolean;
  outOfRange: boolean;
  controllable: boolean;
}

export interface DriverContribution {
  group: string;
  label: string;
  contributionPp: number;
}

export interface TargetForecast {
  target: string;
  label: string;
  currentPct: number | null;
  predictedPct: number;
  p10Pct: number;
  p90Pct: number;
  referencePct: number;
  drivers: DriverContribution[];
}

export interface Forecast {
  companyId: number;
  asOf: string;
  horizonMonths: number;
  modelVersion: string;
  targets: TargetForecast[];
  inputs: FeatureValue[];
  warnings: string[];
  disclaimer: string;
}

export interface ChangedDriver {
  feature: string;
  label: string;
  kpiCode: string | null;
  unit: string | null;
  from: number;
  to: number;
  propagated: boolean;
}

export interface TargetDelta {
  target: string;
  label: string;
  baselinePct: number;
  scenarioPct: number;
  deltaPp: number;
  scenarioP10Pct: number;
  scenarioP90Pct: number;
  drivers: DriverContribution[];
}

export interface WhatIf {
  companyId: number;
  asOf: string;
  propagated: boolean;
  changedDrivers: ChangedDriver[];
  targets: TargetDelta[];
  computeMicros: number;
}

export interface Lever {
  kpiCode: string;
  kpiName: string;
  perspective: Perspective;
  feature: string;
  currentValue: number | null;
  targetValue: number | null;
  unit: string;
  deltaEbitdaPp: number;
  deltaRosPp: number;
  deltaGrowthPp: number;
  currentImputed: boolean;
}

export interface Recommendation {
  rank: number;
  severity: "RED" | "YELLOW" | "DATA_GAP";
  kpiCodes: string[];
  perspective: Perspective;
  title: string;
  description: string;
  phase: number;
  phaseLabel: string;
  effort: string;
  priority: number;
  expectedImpact: Lever | null;
  upstreamDrivers: string[];
  thesisRef: string | null;
}

export interface Recommendations {
  companyId: number;
  asOf: string;
  items: Recommendation[];
  method: string;
}

export interface DuPontFactors {
  netMargin: number | null;
  assetTurnover: number | null;
  equityMultiplier: number | null;
  roe: number | null;
  operatingMargin: number | null;
  roa: number | null;
}

export interface DuPont {
  period: string;
  factors: DuPontFactors;
  previousPeriod: string | null;
  previous: DuPontFactors | null;
  roeChangeAttribution: { marginShare: number | null; turnoverShare: number | null; leverageShare: number | null } | null;
  note: string | null;
}

export interface SurveyResult {
  period: string;
  type: "NPS_0_10" | "LIKERT_1_5";
  responses: number;
  nps: number | null;
  npsIsProxy: boolean;
  csat: number | null;
  promotersPct: number | null;
  detractorsPct: number | null;
}

export interface ProblemDetail {
  status: number;
  title?: string;
  detail?: string;
  errors?: string[];
}
