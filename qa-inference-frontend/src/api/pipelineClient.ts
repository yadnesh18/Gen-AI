import type {
  PipelineExecutionResponse,
  VariationsEvaluationResponse,
} from '../types/pipeline';
import { parseApiError, parseClientException } from '../utils/errorParser';

export interface PipelineClientOptions {
  baseUrl?: string;
}

function resolveBaseUrl(baseUrl?: string): string {
  const envBaseUrl = import.meta.env.VITE_API_BASE_URL || '';
  return (baseUrl?.trim() || envBaseUrl).replace(/\/+$/, '');
}

async function fetchJson<T>(url: string, init?: RequestInit): Promise<T> {
  try {
    const response = await fetch(url, {
      ...init,
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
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

export async function runPortfolioPipeline(
  query: string,
  includeAiSummary = false,
  options: PipelineClientOptions = {}
): Promise<PipelineExecutionResponse> {
  const baseUrl = resolveBaseUrl(options.baseUrl);
  return fetchJson<PipelineExecutionResponse>(`${baseUrl}/api/v1/portfolio/pipeline`, {
    method: 'POST',
    body: JSON.stringify({ query, includeAiSummary }),
  });
}

export async function fetchTenVariations(
  options: PipelineClientOptions = {}
): Promise<VariationsEvaluationResponse> {
  const baseUrl = resolveBaseUrl(options.baseUrl);
  return fetchJson<VariationsEvaluationResponse>(`${baseUrl}/api/v1/portfolio/variations`, {
    method: 'GET',
  });
}
