import React, { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, Loader2, RefreshCw, XCircle } from 'lucide-react';
import { fetchTenVariations } from '../api/pipelineClient';
import type { ApiError } from '../types/chat';
import type { VariationsEvaluationResponse } from '../types/pipeline';

interface VariationsPanelProps {
  apiBaseUrl: string;
}

export const VariationsPanel: React.FC<VariationsPanelProps> = ({ apiBaseUrl }) => {
  const [report, setReport] = useState<VariationsEvaluationResponse | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadReport = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await fetchTenVariations({ baseUrl: apiBaseUrl });
      setReport(data);
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Failed to evaluate ten natural-language variations.');
    } finally {
      setIsLoading(false);
    }
  }, [apiBaseUrl]);

  useEffect(() => {
    let active = true;
    fetchTenVariations({ baseUrl: apiBaseUrl })
      .then((data) => {
        if (active) {
          setReport(data);
          setError(null);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          const apiErr = err as ApiError;
          setError(apiErr.message || 'Failed to evaluate ten natural-language variations.');
        }
      });
    return () => {
      active = false;
    };
  }, [apiBaseUrl]);

  return (
    <div className="flex-1 overflow-y-auto px-4 py-6">
      <div className="max-w-6xl mx-auto space-y-5">
        <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs">
          <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
            <div>
              <h2 className="text-base font-bold text-gray-900 dark:text-gray-100">
                7.7 Ten Natural Language Variations
              </h2>
              <p className="text-xs text-gray-500 dark:text-gray-400">
                Automated intent-classification benchmark across ten natural-language portfolio query variations.
              </p>
            </div>
            <button
              type="button"
              onClick={loadReport}
              disabled={isLoading}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-gray-100 dark:bg-gray-800 hover:bg-gray-200 dark:hover:bg-gray-700 text-xs font-semibold text-gray-800 dark:text-gray-200 transition-colors cursor-pointer"
            >
              {isLoading ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <RefreshCw className="w-3.5 h-3.5" />}
              Re-run Evaluation
            </button>
          </div>

          {error && (
            <div className="p-3 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-xs text-red-700 dark:text-red-300">
              {error}
            </div>
          )}

          {report && (
            <>
              <div className="grid grid-cols-3 gap-3 mb-5 text-xs">
                <div className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800">
                  <div className="text-[10px] uppercase font-semibold text-gray-500 dark:text-gray-400">
                    Total Queries
                  </div>
                  <div className="mt-1 text-lg font-bold text-gray-900 dark:text-gray-100">
                    {report.totalQueries}
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-emerald-50/70 dark:bg-emerald-950/30">
                  <div className="text-[10px] uppercase font-semibold text-emerald-600 dark:text-emerald-400">
                    Matched Intents
                  </div>
                  <div className="mt-1 text-lg font-bold text-emerald-700 dark:text-emerald-300">
                    {report.matchedCount} / {report.totalQueries}
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-blue-50/70 dark:bg-blue-950/30">
                  <div className="text-[10px] uppercase font-semibold text-blue-600 dark:text-blue-400">
                    Accuracy
                  </div>
                  <div className="mt-1 text-lg font-bold text-blue-700 dark:text-blue-300">
                    {report.accuracyPercentage}%
                  </div>
                </div>
              </div>

              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse text-xs">
                  <thead>
                    <tr className="border-b border-gray-200 dark:border-gray-800 text-gray-500 dark:text-gray-400">
                      <th className="py-2.5 pr-3 font-semibold">#</th>
                      <th className="py-2.5 pr-3 font-semibold">Natural Language Query</th>
                      <th className="py-2.5 pr-3 font-semibold">Expected Intent</th>
                      <th className="py-2.5 pr-3 font-semibold">Predicted Intent</th>
                      <th className="py-2.5 pr-3 font-semibold">Confidence</th>
                      <th className="py-2.5 text-center font-semibold">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.variations.map((v) => (
                      <tr
                        key={v.id}
                        className="border-b border-gray-100 dark:border-gray-800/60 text-gray-800 dark:text-gray-200"
                      >
                        <td className="py-2.5 pr-3 font-mono text-gray-500">{v.id}</td>
                        <td className="py-2.5 pr-3">
                          <div className="font-medium">{v.originalQuery}</div>
                          <div className="text-[11px] font-mono text-gray-500 dark:text-gray-400 mt-0.5">
                            {v.normalizedQuery}
                          </div>
                        </td>
                        <td className="py-2.5 pr-3 font-mono text-[11px]">{v.expectedIntent}</td>
                        <td className="py-2.5 pr-3 font-mono text-[11px] text-indigo-600 dark:text-indigo-400 font-semibold">
                          {v.predictedIntent}
                        </td>
                        <td className="py-2.5 pr-3 font-mono">
                          {Math.round(v.confidence * 100)}%
                        </td>
                        <td className="py-2.5 text-center">
                          {v.matched ? (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-emerald-100 dark:bg-emerald-900/40 text-emerald-700 dark:text-emerald-300 font-semibold">
                              <CheckCircle2 className="w-3.5 h-3.5" />
                              PASS
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-red-100 dark:bg-red-900/40 text-red-700 dark:text-red-300 font-semibold">
                              <XCircle className="w-3.5 h-3.5" />
                              FAIL
                            </span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </section>
      </div>
    </div>
  );
};
