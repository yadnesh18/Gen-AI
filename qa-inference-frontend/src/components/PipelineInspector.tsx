import React, { useState } from 'react';
import {
  Braces,
  CheckCircle2,
  Database,
  Filter,
  Loader2,
  Play,
  Sparkles,
  Tag,
  Target,
  Type,
} from 'lucide-react';
import { runPortfolioPipeline } from '../api/pipelineClient';
import type { ApiError } from '../types/chat';
import type { PipelineExecutionResponse } from '../types/pipeline';

interface PipelineInspectorProps {
  apiBaseUrl: string;
}

const SAMPLE_QUERIES = [
  "What's the total portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?",
  "Show holdings for Mid-Cap Equities owned by Alice purchased after 2024-01-01.",
  "What is the annual return and CAGR performance for Alice's Large-Cap Equities?",
  "Give me the asset allocation breakdown across equities and bonds for Alice.",
];

export const PipelineInspector: React.FC<PipelineInspectorProps> = ({ apiBaseUrl }) => {
  const [query, setQuery] = useState(SAMPLE_QUERIES[0]);
  const [includeAiSummary, setIncludeAiSummary] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<PipelineExecutionResponse | null>(null);

  const handleRun = async (e?: React.FormEvent) => {
    e?.preventDefault();
    const trimmed = query.trim();
    if (!trimmed || isLoading) return;

    setIsLoading(true);
    setError(null);
    try {
      const data = await runPortfolioPipeline(trimmed, includeAiSummary, {
        baseUrl: apiBaseUrl,
      });
      setResult(data);
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Failed to execute portfolio NL pipeline.');
    } finally {
      setIsLoading(false);
    }
  };

  const formatCurrency = (val: number, currency = 'USD') =>
    new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(val);

  return (
    <div className="flex-1 overflow-y-auto px-4 py-6">
      <div className="max-w-5xl mx-auto space-y-6">
        {/* Query Input Card */}
        <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs">
          <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
            <div>
              <h2 className="text-base font-bold text-gray-900 dark:text-gray-100">
                Portfolio Natural-Language Pipeline
              </h2>
              <p className="text-xs text-gray-500 dark:text-gray-400">
                Inspect Text Normalization, Intent Classification, Entity & Filter Extraction, Structured Request, and Portfolio Execution.
              </p>
            </div>
          </div>

          <form onSubmit={handleRun} className="space-y-3">
            <div className="flex flex-col sm:flex-row gap-2">
              <input
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Enter a portfolio natural-language query..."
                className="flex-1 px-3.5 py-2.5 rounded-xl border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800 text-sm text-gray-900 dark:text-gray-100 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
              <button
                type="submit"
                disabled={isLoading || !query.trim()}
                className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-semibold transition-colors cursor-pointer"
              >
                {isLoading ? (
                  <Loader2 className="w-4 h-4 animate-spin" />
                ) : (
                  <Play className="w-4 h-4" />
                )}
                Run Pipeline
              </button>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex flex-wrap gap-1.5">
                {SAMPLE_QUERIES.map((sample, idx) => (
                  <button
                    key={sample}
                    type="button"
                    onClick={() => setQuery(sample)}
                    className="px-2.5 py-1 rounded-lg text-xs bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300 hover:bg-blue-50 dark:hover:bg-blue-900/30 hover:text-blue-600 dark:hover:text-blue-300 transition-colors cursor-pointer"
                  >
                    Sample {idx + 1}
                  </button>
                ))}
              </div>

              <label className="inline-flex items-center gap-2 text-xs text-gray-600 dark:text-gray-400 cursor-pointer">
                <input
                  type="checkbox"
                  checked={includeAiSummary}
                  onChange={(e) => setIncludeAiSummary(e.target.checked)}
                  className="rounded border-gray-300 text-blue-600 focus:ring-blue-500"
                />
                Include AI Summary (via LLM)
              </label>
            </div>
          </form>

          {error && (
            <div className="mt-4 p-3 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-xs text-red-700 dark:text-red-300">
              {error}
            </div>
          )}
        </section>

        {result && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {/* 7.1 Text Normalization Output */}
            <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
              <div className="flex items-center gap-2 mb-3">
                <Type className="w-4 h-4 text-blue-500" />
                <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                  7.1 Text Normalization Output
                </h3>
              </div>
              <div className="space-y-2.5 text-xs">
                <div>
                  <span className="font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider text-[10px]">
                    Original Query
                  </span>
                  <p className="mt-1 p-2.5 rounded-lg bg-gray-50 dark:bg-gray-800 font-mono text-gray-800 dark:text-gray-200">
                    {result.normalization.originalQuery}
                  </p>
                </div>
                <div>
                  <span className="font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider text-[10px]">
                    Normalized Query
                  </span>
                  <p className="mt-1 p-2.5 rounded-lg bg-blue-50/70 dark:bg-blue-950/30 border border-blue-200/70 dark:border-blue-800/50 font-mono text-blue-900 dark:text-blue-200">
                    {result.normalization.normalizedQuery}
                  </p>
                </div>
                {result.normalization.appliedSteps.length > 0 && (
                  <div className="flex flex-wrap gap-1.5 pt-1">
                    {result.normalization.appliedSteps.map((step) => (
                      <span
                        key={step}
                        className="px-2 py-0.5 rounded-md bg-gray-100 dark:bg-gray-800 text-[11px] text-gray-600 dark:text-gray-300"
                      >
                        {step}
                      </span>
                    ))}
                  </div>
                )}
              </div>
            </section>

            {/* 7.2 Intent Classification Output */}
            <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
              <div className="flex items-center gap-2 mb-3">
                <Target className="w-4 h-4 text-indigo-500" />
                <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                  7.2 Intent Classification Output
                </h3>
              </div>
              <div className="space-y-3 text-xs">
                <div className="flex items-center justify-between p-3 rounded-xl bg-indigo-50/70 dark:bg-indigo-950/30 border border-indigo-200/70 dark:border-indigo-800/50">
                  <div>
                    <div className="text-[10px] uppercase font-semibold text-indigo-600 dark:text-indigo-400">
                      Classified Intent
                    </div>
                    <div className="text-base font-bold font-mono text-indigo-900 dark:text-indigo-200 mt-0.5">
                      {result.intentClassification.intent}
                    </div>
                  </div>
                  <div className="text-right">
                    <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                      Confidence
                    </div>
                    <div className="text-base font-bold text-emerald-600 dark:text-emerald-400 mt-0.5">
                      {Math.round(result.intentClassification.confidence * 100)}%
                    </div>
                  </div>
                </div>
                <div>
                  <span className="font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider text-[10px]">
                    Matched Cues
                  </span>
                  <div className="flex flex-wrap gap-1.5 mt-1">
                    {result.intentClassification.matchedKeywords.map((kw) => (
                      <span
                        key={kw}
                        className="px-2 py-0.5 rounded-md bg-indigo-100 dark:bg-indigo-900/40 text-indigo-700 dark:text-indigo-300 font-mono text-[11px]"
                      >
                        {kw}
                      </span>
                    ))}
                  </div>
                </div>
                <p className="text-gray-600 dark:text-gray-400">
                  {result.intentClassification.rationale}
                </p>
              </div>
            </section>

            {/* 7.3 Entity Extraction Output */}
            <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
              <div className="flex items-center gap-2 mb-3">
                <Tag className="w-4 h-4 text-emerald-500" />
                <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                  7.3 Entity Extraction Output
                </h3>
              </div>
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800 border border-gray-200/70 dark:border-gray-700">
                  <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                    Asset Class
                  </div>
                  <div className="mt-1 text-sm font-bold text-gray-900 dark:text-gray-100">
                    {result.entityExtraction.assetClass || 'Not specified'}
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800 border border-gray-200/70 dark:border-gray-700">
                  <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                    Market Cap
                  </div>
                  <div className="mt-1 text-sm font-bold text-gray-900 dark:text-gray-100">
                    {result.entityExtraction.marketCap || 'Not specified'}
                  </div>
                </div>
              </div>
              {result.entityExtraction.entities.length > 0 && (
                <div className="mt-3 space-y-1">
                  {result.entityExtraction.entities.map((item) => (
                    <div
                      key={item.name}
                      className="flex items-center justify-between text-xs px-2.5 py-1.5 rounded-lg bg-emerald-50/60 dark:bg-emerald-950/20 text-emerald-900 dark:text-emerald-200"
                    >
                      <span className="font-medium">{item.name}: {item.value}</span>
                      <span className="font-mono text-[11px] opacity-75">matched "{item.rawMatch}"</span>
                    </div>
                  ))}
                </div>
              )}
            </section>

            {/* 7.4 Filter Extraction Output */}
            <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
              <div className="flex items-center gap-2 mb-3">
                <Filter className="w-4 h-4 text-amber-500" />
                <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                  7.4 Filter Extraction Output
                </h3>
              </div>
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800 border border-gray-200/70 dark:border-gray-700">
                  <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                    Purchase Date
                  </div>
                  <div className="mt-1 text-sm font-bold text-gray-900 dark:text-gray-100">
                    {result.filterExtraction.purchaseDate
                      ? `${result.filterExtraction.purchaseDate.operator} ${
                          result.filterExtraction.purchaseDate.fromDate || ''
                        }${
                          result.filterExtraction.purchaseDate.toDate &&
                          result.filterExtraction.purchaseDate.operator === 'BETWEEN'
                            ? ` → ${result.filterExtraction.purchaseDate.toDate}`
                            : result.filterExtraction.purchaseDate.operator === 'BEFORE'
                            ? result.filterExtraction.purchaseDate.toDate || ''
                            : ''
                        }`.trim()
                      : 'Not specified'}
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800 border border-gray-200/70 dark:border-gray-700">
                  <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                    Owner
                  </div>
                  <div className="mt-1 text-sm font-bold text-gray-900 dark:text-gray-100">
                    {result.filterExtraction.owner || 'Not specified'}
                  </div>
                </div>
              </div>
              {result.filterExtraction.filters.length > 0 && (
                <div className="mt-3 space-y-1">
                  {result.filterExtraction.filters.map((item) => (
                    <div
                      key={item.name}
                      className="flex items-center justify-between text-xs px-2.5 py-1.5 rounded-lg bg-amber-50/70 dark:bg-amber-950/20 text-amber-900 dark:text-amber-200"
                    >
                      <span className="font-medium">{item.name}: {item.value}</span>
                      <span className="font-mono text-[11px] opacity-75">matched "{item.rawMatch}"</span>
                    </div>
                  ))}
                </div>
              )}
            </section>

            {/* 7.5 Structured Execution Request */}
            <section className="md:col-span-2 rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
              <div className="flex items-center gap-2 mb-3">
                <Braces className="w-4 h-4 text-purple-500" />
                <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                  7.5 Structured Execution Request (JSON)
                </h3>
              </div>
              <pre className="p-3.5 rounded-xl bg-gray-950 text-emerald-300 text-xs font-mono overflow-x-auto">
                {JSON.stringify(result.structuredRequest, null, 2)}
              </pre>
            </section>

            {/* 7.6 Portfolio Service Execution */}
            <section className="md:col-span-2 rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Database className="w-4 h-4 text-blue-600" />
                  <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                    7.6 Portfolio Service Execution
                  </h3>
                </div>
                <div className="flex items-center gap-2 text-xs">
                  <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full bg-emerald-100 dark:bg-emerald-900/40 text-emerald-700 dark:text-emerald-300 font-semibold">
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    {result.executionResult.status}
                  </span>
                  <span className="text-gray-500 dark:text-gray-400">
                    {result.executionResult.executionTimeMs} ms
                  </span>
                </div>
              </div>

              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-blue-50/70 dark:bg-blue-950/30">
                  <div className="text-[10px] uppercase font-semibold text-blue-600 dark:text-blue-400">
                    Total Portfolio Value
                  </div>
                  <div className="mt-1 text-base font-bold text-gray-900 dark:text-gray-100">
                    {formatCurrency(result.executionResult.totalValue, result.executionResult.currency)}
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800">
                  <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                    Cost Basis
                  </div>
                  <div className="mt-1 text-base font-bold text-gray-900 dark:text-gray-100">
                    {formatCurrency(result.executionResult.totalCostBasis, result.executionResult.currency)}
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-emerald-50/70 dark:bg-emerald-950/30">
                  <div className="text-[10px] uppercase font-semibold text-emerald-600 dark:text-emerald-400">
                    Unrealized Gain
                  </div>
                  <div className="mt-1 text-base font-bold text-emerald-700 dark:text-emerald-300">
                    {formatCurrency(result.executionResult.unrealizedGain, result.executionResult.currency)} ({result.executionResult.returnPct}%)
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800">
                  <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                    Matched Holdings
                  </div>
                  <div className="mt-1 text-base font-bold text-gray-900 dark:text-gray-100">
                    {result.executionResult.matchedHoldingsCount}
                  </div>
                </div>
              </div>

              <p className="text-xs text-gray-700 dark:text-gray-300 bg-gray-50 dark:bg-gray-800/70 px-3 py-2 rounded-lg">
                {result.executionResult.summary}
              </p>

              {result.executionResult.holdings.length > 0 && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse text-xs">
                    <thead>
                      <tr className="border-b border-gray-200 dark:border-gray-800 text-gray-500 dark:text-gray-400">
                        <th className="py-2 pr-3 font-semibold">Symbol</th>
                        <th className="py-2 pr-3 font-semibold">Holding</th>
                        <th className="py-2 pr-3 font-semibold">Asset Class</th>
                        <th className="py-2 pr-3 font-semibold">Market Cap</th>
                        <th className="py-2 pr-3 font-semibold">Owner</th>
                        <th className="py-2 pr-3 font-semibold">Purchase Date</th>
                        <th className="py-2 text-right font-semibold">Market Value</th>
                      </tr>
                    </thead>
                    <tbody>
                      {result.executionResult.holdings.map((h) => (
                        <tr
                          key={h.holdingId}
                          className="border-b border-gray-100 dark:border-gray-800/60 text-gray-800 dark:text-gray-200"
                        >
                          <td className="py-2 pr-3 font-mono font-semibold text-blue-600 dark:text-blue-400">
                            {h.symbol}
                          </td>
                          <td className="py-2 pr-3">{h.name}</td>
                          <td className="py-2 pr-3">{h.assetClass}</td>
                          <td className="py-2 pr-3">{h.marketCap}</td>
                          <td className="py-2 pr-3">{h.owner}</td>
                          <td className="py-2 pr-3 font-mono">{h.purchaseDate}</td>
                          <td className="py-2 text-right font-mono font-semibold">
                            {formatCurrency(h.marketValue, result.executionResult.currency)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              {result.aiSummary && (
                <div className="p-3.5 rounded-xl bg-indigo-50/70 dark:bg-indigo-950/30 border border-indigo-200 dark:border-indigo-800/60">
                  <div className="flex items-center gap-1.5 text-xs font-semibold text-indigo-700 dark:text-indigo-300 mb-1">
                    <Sparkles className="w-3.5 h-3.5" />
                    LLM Inference Summary
                  </div>
                  <p className="text-xs text-gray-800 dark:text-gray-200 whitespace-pre-wrap">
                    {result.aiSummary}
                  </p>
                </div>
              )}
            </section>
          </div>
        )}
      </div>
    </div>
  );
};
