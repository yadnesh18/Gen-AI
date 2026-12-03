export type PortfolioIntent =
  | 'GET_PORTFOLIO_VALUE'
  | 'GET_PORTFOLIO_HOLDINGS'
  | 'GET_PORTFOLIO_PERFORMANCE'
  | 'GET_ASSET_ALLOCATION'
  | 'GET_PORTFOLIO_RISK'
  | 'UNKNOWN';

export interface NormalizationResult {
  originalQuery: string;
  normalizedQuery: string;
  appliedSteps: string[];
}

export interface IntentClassificationResult {
  intent: PortfolioIntent;
  confidence: number;
  matchedKeywords: string[];
  rationale: string;
}

export interface ExtractedItem {
  name: string;
  value: string;
  rawMatch: string;
}

export interface ExtractedEntities {
  assetClass: string | null;
  marketCap: string | null;
  entities: ExtractedItem[];
}

export interface PurchaseDateFilter {
  operator: 'AFTER' | 'BEFORE' | 'ON' | 'BETWEEN' | string;
  fromDate: string | null;
  toDate: string | null;
  rawExpression: string;
}

export interface ExtractedFilters {
  purchaseDate: PurchaseDateFilter | null;
  owner: string | null;
  filters: ExtractedItem[];
}

export interface PortfolioExecutionRequest {
  requestId: string;
  intent: PortfolioIntent;
  entities: Record<string, string>;
  filters: Record<string, unknown>;
  currency: string;
  includeBreakdown: boolean;
}

export interface PortfolioHolding {
  holdingId: string;
  symbol: string;
  name: string;
  assetClass: string;
  marketCap: string;
  owner: string;
  purchaseDate: string;
  quantity: number;
  unitPrice: number;
  marketValue: number;
  costBasis: number;
  annualReturnPct: number;
}

export interface PortfolioExecutionResult {
  requestId: string;
  status: string;
  intent: PortfolioIntent;
  matchedHoldingsCount: number;
  totalValue: number;
  totalCostBasis: number;
  unrealizedGain: number;
  returnPct: number;
  currency: string;
  summary: string;
  breakdownByAssetClass: Record<string, number>;
  holdings: PortfolioHolding[];
  executionTimeMs: number;
}

export interface PipelineExecutionResponse {
  normalization: NormalizationResult;
  intentClassification: IntentClassificationResult;
  entityExtraction: ExtractedEntities;
  filterExtraction: ExtractedFilters;
  structuredRequest: PortfolioExecutionRequest;
  executionResult: PortfolioExecutionResult;
  aiSummary?: string | null;
}

export interface QueryVariationResult {
  id: number;
  originalQuery: string;
  normalizedQuery: string;
  expectedIntent: PortfolioIntent;
  predictedIntent: PortfolioIntent;
  matched: boolean;
  confidence: number;
  entities: ExtractedEntities;
  filters: ExtractedFilters;
}

export interface VariationsEvaluationResponse {
  totalQueries: number;
  matchedCount: number;
  accuracyPercentage: number;
  variations: QueryVariationResult[];
}
