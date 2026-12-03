import type {
  AgentQueryResponse,
  ConversationDocument,
  InsightsResponse,
  KnowledgeDocumentItem,
  MutualFundItem,
  PortfolioReportResponse,
  RagQueryResponse,
  ReportSummaryItem,
  TransactionItem,
  UserIdentity,
} from '../types/wealth';
import { parseApiError, parseClientException } from '../utils/errorParser';

export interface WealthClientOptions {
  baseUrl?: string;
  user: UserIdentity;
}

function resolveBaseUrl(baseUrl?: string): string {
  const envBaseUrl = import.meta.env.VITE_API_BASE_URL || '';
  return (baseUrl?.trim() || envBaseUrl).replace(/\/+$/, '');
}

function authHeaders(user: UserIdentity): Record<string, string> {
  return {
    'X-User-Id': user.userId,
    'X-User-Role': user.role,
  };
}

async function requestJson<T>(url: string, user: UserIdentity, init?: RequestInit): Promise<T> {
  try {
    const isFormData = init?.body instanceof FormData;
    const response = await fetch(url, {
      ...init,
      headers: {
        ...(isFormData ? {} : { 'Content-Type': 'application/json' }),
        Accept: 'application/json',
        ...authHeaders(user),
        ...(init?.headers || {}),
      },
    });
    const rawText = await response.text();
    if (!response.ok) {
      throw parseApiError(response.status, response.statusText, rawText);
    }
    return JSON.parse(rawText) as T;
  } catch (err: unknown) {
    if (typeof err === 'object' && err !== null && 'status' in err && 'message' in err) {
      throw err;
    }
    throw parseClientException(err, false);
  }
}

export async function runAgentQuery(
  payload: { query: string; owner?: string; sessionId?: string; useLlmPlanner?: boolean; includeAiExplanation?: boolean },
  options: WealthClientOptions
): Promise<AgentQueryResponse> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<AgentQueryResponse>(`${base}/api/v1/agent/query`, options.user, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export async function fetchConversations(options: WealthClientOptions): Promise<ConversationDocument[]> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<ConversationDocument[]>(`${base}/api/v1/conversations`, options.user, { method: 'GET' });
}

export async function fetchConversation(sessionId: string, options: WealthClientOptions): Promise<ConversationDocument> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<ConversationDocument>(`${base}/api/v1/conversations/${encodeURIComponent(sessionId)}`, options.user, {
    method: 'GET',
  });
}

export async function deleteConversation(sessionId: string, options: WealthClientOptions): Promise<void> {
  const base = resolveBaseUrl(options.baseUrl);
  await requestJson(`${base}/api/v1/conversations/${encodeURIComponent(sessionId)}`, options.user, {
    method: 'DELETE',
  });
}

export async function fetchInsights(
  owner: string | undefined,
  includeAiInterpretation: boolean,
  options: WealthClientOptions
): Promise<InsightsResponse> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<InsightsResponse>(`${base}/api/v1/insights/analyze`, options.user, {
    method: 'POST',
    body: JSON.stringify({ owner, focusArea: 'ALL', includeAiInterpretation }),
  });
}

export async function fetchMutualFunds(owner: string | undefined, options: WealthClientOptions): Promise<MutualFundItem[]> {
  const base = resolveBaseUrl(options.baseUrl);
  const qs = owner ? `?owner=${encodeURIComponent(owner)}` : '';
  return requestJson<MutualFundItem[]>(`${base}/api/v1/portfolio/mutual-funds${qs}`, options.user, { method: 'GET' });
}

export async function fetchTransactions(owner: string | undefined, options: WealthClientOptions): Promise<TransactionItem[]> {
  const base = resolveBaseUrl(options.baseUrl);
  const qs = owner ? `?owner=${encodeURIComponent(owner)}` : '';
  return requestJson<TransactionItem[]>(`${base}/api/v1/portfolio/transactions${qs}`, options.user, { method: 'GET' });
}

export async function fetchDocuments(options: WealthClientOptions): Promise<KnowledgeDocumentItem[]> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<KnowledgeDocumentItem[]>(`${base}/api/v1/documents`, options.user, { method: 'GET' });
}

export async function uploadDocumentFile(
  file: File,
  title: string,
  category: string,
  options: WealthClientOptions
): Promise<KnowledgeDocumentItem> {
  const base = resolveBaseUrl(options.baseUrl);
  const form = new FormData();
  form.append('file', file);
  if (title.trim()) form.append('title', title.trim());
  form.append('category', category);
  return requestJson<KnowledgeDocumentItem>(`${base}/api/v1/documents/upload`, options.user, {
    method: 'POST',
    body: form,
  });
}

export async function askRagQuestion(
  question: string,
  topK: number,
  options: WealthClientOptions
): Promise<RagQueryResponse> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<RagQueryResponse>(`${base}/api/v1/rag/ask`, options.user, {
    method: 'POST',
    body: JSON.stringify({ question, topK }),
  });
}

export async function generateReport(
  owner: string | undefined,
  periodLabel: string,
  includeAiSummary: boolean,
  options: WealthClientOptions
): Promise<PortfolioReportResponse> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<PortfolioReportResponse>(`${base}/api/v1/reports/generate`, options.user, {
    method: 'POST',
    body: JSON.stringify({ owner, periodLabel, includeAiSummary }),
  });
}

export async function fetchReports(options: WealthClientOptions): Promise<ReportSummaryItem[]> {
  const base = resolveBaseUrl(options.baseUrl);
  return requestJson<ReportSummaryItem[]>(`${base}/api/v1/reports`, options.user, { method: 'GET' });
}

export async function downloadReportPdf(reportId: string, options: WealthClientOptions): Promise<Blob> {
  const base = resolveBaseUrl(options.baseUrl);
  const response = await fetch(`${base}/api/v1/reports/${encodeURIComponent(reportId)}/pdf`, {
    method: 'GET',
    headers: authHeaders(options.user),
  });
  if (!response.ok) {
    const raw = await response.text();
    throw parseApiError(response.status, response.statusText, raw);
  }
  return response.blob();
}
