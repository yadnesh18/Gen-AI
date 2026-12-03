export interface UserIdentity {
  userId: string;
  displayName: string;
  role: 'ROLE_USER' | 'ROLE_ADVISOR' | 'ROLE_ADMIN';
  defaultOwner?: string;
}

export const DEMO_USERS: UserIdentity[] = [
  { userId: 'alice', displayName: 'Alice (User)', role: 'ROLE_USER', defaultOwner: 'Alice' },
  { userId: 'bob', displayName: 'Bob (User)', role: 'ROLE_USER', defaultOwner: 'Bob' },
  { userId: 'john.doe', displayName: 'John Doe (User)', role: 'ROLE_USER', defaultOwner: 'John Doe' },
  { userId: 'advisor', displayName: 'Advisor (All)', role: 'ROLE_ADVISOR', defaultOwner: 'Alice' },
];

export interface ProposedToolCall {
  toolName: string;
  reason: string;
  parameters: Record<string, unknown>;
}

export interface AgentToolPlan {
  goal: string;
  plannerSource: string;
  toolCalls: ProposedToolCall[];
}

export interface ToolExecutionTrace {
  stepNumber: number;
  toolName: string;
  validated: boolean;
  status: string;
  executionTimeMs: number;
  summary: string;
  data: unknown;
}

export interface AgentQueryResponse {
  requestId: string;
  sessionId?: string | null;
  resolvedQuery?: string | null;
  status: string;
  actor: string;
  targetOwner: string | null;
  plan: AgentToolPlan;
  traces: ToolExecutionTrace[];
  verifiedMetrics: Record<string, unknown>;
  aiExplanation: string;
  disclaimer: string;
}

export interface ConversationTurn {
  role: 'user' | 'assistant';
  content: string;
  resolvedQuery?: string;
  intent?: string;
  targetOwner?: string;
  timestamp: string;
}

export interface ConversationDocument {
  sessionId: string;
  userId: string;
  title: string;
  createdAt: string;
  updatedAt: string;
  turns: ConversationTurn[];
}

export interface InsightObservation {
  category: string;
  severity: 'POSITIVE' | 'WATCH' | 'INFO' | string;
  title: string;
  factualDetail: string;
}

export interface InsightsResponse {
  owner: string;
  focusArea: string;
  generatedAt: string;
  factualMetrics: Record<string, unknown>;
  observations: InsightObservation[];
  aiInterpretation: string;
  disclaimer: string;
}

export interface MutualFundItem {
  fundCode: string;
  fundName: string;
  category: string;
  assetClass: string;
  riskRating: string;
  owner: string;
  nav: number;
  expenseRatioPct: number;
  oneYearReturnPct: number;
  threeYearCagrPct: number;
  investedAmount: number;
  currentValue: number;
  purchaseDate: string;
}

export interface TransactionItem {
  transactionId: string;
  owner: string;
  symbol: string;
  assetType: string;
  transactionType: string;
  quantity: number;
  price: number;
  amount: number;
  transactionDate: string;
  notes: string;
}

export interface KnowledgeDocumentItem {
  documentId: string;
  title: string;
  category: string;
  contentType: string;
  owner: string;
  allowedRoles: string[];
  chunkCount: number;
  uploadedBy: string;
  uploadedAt: string;
}

export interface DocumentCitation {
  documentId: string;
  documentTitle: string;
  chunkIndex: number;
  score: number;
  excerpt: string;
}

export interface RagQueryResponse {
  question: string;
  answer: string;
  grounded: boolean;
  informationAvailable: boolean;
  citations: DocumentCitation[];
}

export interface PortfolioReportResponse {
  reportId: string;
  owner: string;
  title: string;
  periodLabel: string;
  generatedAt: string;
  totalValue: number;
  totalCostBasis: number;
  unrealizedGain: number;
  returnPct: number;
  assetAllocationPct: Record<string, number>;
  keyHighlights: string[];
  aiSummary: string;
  pdfDownloadUrl: string;
}

export interface ReportSummaryItem {
  reportId: string;
  owner: string;
  title: string;
  periodLabel: string;
  generatedAt: string;
  totalValue: number;
  returnPct: number;
  pdfDownloadUrl: string;
}
