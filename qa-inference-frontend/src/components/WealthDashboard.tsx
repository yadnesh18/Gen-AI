import React, { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  ArrowUpRight,
  BarChart3,
  Info,
  Loader2,
  PieChart,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  TrendingUp,
} from 'lucide-react';
import { fetchInsights, fetchMutualFunds, fetchTransactions } from '../api/wealthClient';
import type { ApiError } from '../types/chat';
import type {
  InsightsResponse,
  MutualFundItem,
  TransactionItem,
  UserIdentity,
} from '../types/wealth';

interface WealthDashboardProps {
  apiBaseUrl: string;
  currentUser: UserIdentity;
}

const ALLOCATION_COLORS = ['bg-blue-600', 'bg-emerald-500', 'bg-amber-500', 'bg-purple-500'];

export const WealthDashboard: React.FC<WealthDashboardProps> = ({
  apiBaseUrl,
  currentUser,
}) => {
  const [ownerFilter, setOwnerFilter] = useState<string>(currentUser.defaultOwner || 'Alice');
  const [includeAi, setIncludeAi] = useState(true);
  const [insights, setInsights] = useState<InsightsResponse | null>(null);
  const [mutualFunds, setMutualFunds] = useState<MutualFundItem[]>([]);
  const [transactions, setTransactions] = useState<TransactionItem[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const effectiveOwner =
    currentUser.role === 'ROLE_USER' ? currentUser.defaultOwner : ownerFilter || undefined;

  const loadDashboard = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const opts = { baseUrl: apiBaseUrl, user: currentUser };
    try {
      const [ins, funds, txns] = await Promise.all([
        fetchInsights(effectiveOwner, includeAi, opts),
        fetchMutualFunds(effectiveOwner, opts),
        fetchTransactions(effectiveOwner, opts),
      ]);
      setInsights(ins);
      setMutualFunds(funds);
      setTransactions(txns);
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Failed to load financial dashboard.');
    } finally {
      setIsLoading(false);
    }
  }, [apiBaseUrl, currentUser, effectiveOwner, includeAi]);

  useEffect(() => {
    let active = true;
    const opts = { baseUrl: apiBaseUrl, user: currentUser };
    Promise.all([
      fetchInsights(effectiveOwner, includeAi, opts),
      fetchMutualFunds(effectiveOwner, opts),
      fetchTransactions(effectiveOwner, opts),
    ])
      .then(([ins, funds, txns]) => {
        if (active) {
          setInsights(ins);
          setMutualFunds(funds);
          setTransactions(txns);
          setError(null);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          const apiErr = err as ApiError;
          setError(apiErr.message || 'Failed to load financial dashboard.');
        }
      });
    return () => {
      active = false;
    };
  }, [apiBaseUrl, currentUser, effectiveOwner, includeAi]);

  const formatCurrency = (val: unknown) => {
    const num = Number(val ?? 0);
    return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(
      Number.isFinite(num) ? num : 0
    );
  };

  const metrics = insights?.factualMetrics || {};
  const allocation = (metrics.assetAllocationPct as Record<string, number> | undefined) || {};
  const totalMutualFundValue = mutualFunds.reduce((acc, f) => acc + f.currentValue, 0);

  return (
    <div className="flex-1 overflow-y-auto px-4 py-6">
      <div className="max-w-6xl mx-auto space-y-6">
        {/* Controls Bar */}
        <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-bold text-gray-900 dark:text-gray-100">
              Wealth Dashboard & AI Financial Insights
            </h2>
            <p className="text-xs text-gray-500 dark:text-gray-400">
              Deterministic portfolio metrics paired with grounded AI interpretation ({currentUser.displayName}).
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3 text-xs">
            {currentUser.role !== 'ROLE_USER' && (
              <select
                value={ownerFilter}
                onChange={(e) => setOwnerFilter(e.target.value)}
                className="px-3 py-1.5 rounded-lg border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800 text-gray-800 dark:text-gray-100"
                aria-label="Filter owner"
              >
                <option value="Alice">Alice</option>
                <option value="Bob">Bob</option>
                <option value="John Doe">John Doe</option>
                <option value="Sarah">Sarah</option>
                <option value="">All Clients</option>
              </select>
            )}

            <label className="inline-flex items-center gap-1.5 text-gray-600 dark:text-gray-300 cursor-pointer">
              <input
                type="checkbox"
                checked={includeAi}
                onChange={(e) => setIncludeAi(e.target.checked)}
                className="rounded border-gray-300 text-blue-600"
              />
              AI Interpretation
            </label>

            <button
              type="button"
              onClick={loadDashboard}
              disabled={isLoading}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 text-white font-semibold cursor-pointer disabled:opacity-50"
            >
              {isLoading ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <RefreshCw className="w-3.5 h-3.5" />}
              Refresh
            </button>
          </div>
        </section>

        {error && (
          <div className="p-3.5 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-xs text-red-700 dark:text-red-300">
            {error}
          </div>
        )}

        {insights && (
          <>
            {/* KPI Cards */}
            <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
              <div className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
                <div className="text-[11px] font-semibold uppercase text-gray-500 dark:text-gray-400">
                  Total Holdings Value
                </div>
                <div className="mt-1 text-xl font-bold text-gray-900 dark:text-gray-100">
                  {formatCurrency(metrics.totalHoldingsValue)}
                </div>
                <div className="mt-1 text-xs text-gray-500">
                  Cost Basis: {formatCurrency(metrics.totalCostBasis)}
                </div>
              </div>

              <div className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
                <div className="text-[11px] font-semibold uppercase text-gray-500 dark:text-gray-400">
                  Investment Return
                </div>
                <div className="mt-1 text-xl font-bold text-emerald-600 dark:text-emerald-400 flex items-center gap-1">
                  +{String(metrics.portfolioReturnPct ?? 0)}%
                  <ArrowUpRight className="w-4 h-4" />
                </div>
                <div className="mt-1 text-xs text-gray-500">
                  Gain: {formatCurrency(metrics.unrealizedGain)}
                </div>
              </div>

              <div className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
                <div className="text-[11px] font-semibold uppercase text-gray-500 dark:text-gray-400">
                  Mutual Funds Value
                </div>
                <div className="mt-1 text-xl font-bold text-indigo-600 dark:text-indigo-400">
                  {formatCurrency(metrics.mutualFundTotalValue)}
                </div>
                <div className="mt-1 text-xs text-gray-500">
                  {String(metrics.mutualFundCount ?? 0)} active fund(s) ({String(metrics.mutualFundReturnPct ?? 0)}%)
                </div>
              </div>

              <div className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 shadow-xs">
                <div className="text-[11px] font-semibold uppercase text-gray-500 dark:text-gray-400">
                  YoY Snapshot Trend
                </div>
                <div className="mt-1 text-xl font-bold text-blue-600 dark:text-blue-400 flex items-center gap-1">
                  <TrendingUp className="w-4 h-4" />
                  {metrics.yoySnapshotGrowthPct !== undefined ? `+${metrics.yoySnapshotGrowthPct}%` : 'N/A'}
                </div>
                <div className="mt-1 text-xs text-gray-500">
                  {metrics.yoyPeriod ? String(metrics.yoyPeriod) : 'Single period'}
                </div>
              </div>
            </div>

            {/* Allocation & Mutual Fund Distribution Charts */}
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
              <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs">
                <div className="flex items-center gap-2 mb-4">
                  <PieChart className="w-4 h-4 text-blue-600" />
                  <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                    Asset Allocation Breakdown
                  </h3>
                </div>
                <div className="space-y-3">
                  {Object.entries(allocation).map(([assetClass, pct], idx) => (
                    <div key={assetClass} className="space-y-1">
                      <div className="flex justify-between text-xs font-medium text-gray-700 dark:text-gray-300">
                        <span>{assetClass}</span>
                        <span className="font-mono">{pct}%</span>
                      </div>
                      <div className="w-full h-2.5 rounded-full bg-gray-100 dark:bg-gray-800 overflow-hidden">
                        <div
                          className={`h-full rounded-full ${ALLOCATION_COLORS[idx % ALLOCATION_COLORS.length]}`}
                          style={{ width: `${Math.min(100, Math.max(2, Number(pct)))}%` }}
                        />
                      </div>
                    </div>
                  ))}
                </div>
              </section>

              <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs">
                <div className="flex items-center gap-2 mb-4">
                  <BarChart3 className="w-4 h-4 text-indigo-600" />
                  <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                    Mutual Fund Distribution
                  </h3>
                </div>
                {mutualFunds.length === 0 ? (
                  <p className="text-xs text-gray-500">No mutual funds matched for this owner.</p>
                ) : (
                  <div className="space-y-3">
                    {mutualFunds.map((fund) => {
                      const share =
                        totalMutualFundValue > 0
                          ? Math.round((fund.currentValue / totalMutualFundValue) * 100)
                          : 0;
                      return (
                        <div key={fund.fundCode} className="space-y-1">
                          <div className="flex justify-between text-xs">
                            <span className="font-medium text-gray-800 dark:text-gray-200">
                              {fund.fundName} ({fund.category})
                            </span>
                            <span className="font-mono text-gray-600 dark:text-gray-400">
                              {formatCurrency(fund.currentValue)} ({share}%)
                            </span>
                          </div>
                          <div className="w-full h-2.5 rounded-full bg-gray-100 dark:bg-gray-800 overflow-hidden">
                            <div
                              className="h-full rounded-full bg-indigo-500"
                              style={{ width: `${Math.max(4, share)}%` }}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>
            </div>

            {/* AI Insights Panel */}
            <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Sparkles className="w-4 h-4 text-purple-600" />
                  <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                    AI Insights & Verified Observations
                  </h3>
                </div>
                <span className="inline-flex items-center gap-1 text-[11px] px-2.5 py-0.5 rounded-full bg-emerald-100 dark:bg-emerald-900/40 text-emerald-700 dark:text-emerald-300 font-semibold">
                  <ShieldCheck className="w-3.5 h-3.5" />
                  Factual Metrics Verified by Backend
                </span>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                {insights.observations.map((obs) => (
                  <div
                    key={obs.title}
                    className="p-3 rounded-xl bg-gray-50 dark:bg-gray-800/70 border border-gray-200/70 dark:border-gray-700/60 text-xs"
                  >
                    <div className="flex items-center gap-1.5 font-semibold text-gray-900 dark:text-gray-100 mb-1">
                      {obs.severity === 'WATCH' ? (
                        <AlertTriangle className="w-3.5 h-3.5 text-amber-500" />
                      ) : (
                        <Info className="w-3.5 h-3.5 text-blue-500" />
                      )}
                      <span>{obs.title}</span>
                    </div>
                    <p className="text-gray-600 dark:text-gray-300">{obs.factualDetail}</p>
                  </div>
                ))}
              </div>

              <div className="p-4 rounded-xl bg-indigo-50/70 dark:bg-indigo-950/30 border border-indigo-200/70 dark:border-indigo-800/60 text-xs space-y-2">
                <div className="font-semibold text-indigo-700 dark:text-indigo-300 uppercase tracking-wider text-[10px]">
                  AI Interpretation (Educational Only)
                </div>
                <p className="text-gray-800 dark:text-gray-200 whitespace-pre-wrap leading-relaxed">
                  {insights.aiInterpretation}
                </p>
                <p className="text-[11px] text-gray-500 dark:text-gray-400 italic pt-1 border-t border-indigo-200/50 dark:border-indigo-800/40">
                  {insights.disclaimer}
                </p>
              </div>
            </section>

            {/* Recent Transactions Table */}
            <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs">
              <h3 className="text-sm font-bold text-gray-900 dark:text-gray-100 mb-3">
                Recent Portfolio Transactions
              </h3>
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse text-xs">
                  <thead>
                    <tr className="border-b border-gray-200 dark:border-gray-800 text-gray-500 dark:text-gray-400">
                      <th className="py-2 pr-3 font-semibold">Date</th>
                      <th className="py-2 pr-3 font-semibold">Symbol</th>
                      <th className="py-2 pr-3 font-semibold">Type</th>
                      <th className="py-2 pr-3 font-semibold">Owner</th>
                      <th className="py-2 text-right font-semibold">Amount</th>
                    </tr>
                  </thead>
                  <tbody>
                    {transactions.map((t) => (
                      <tr key={t.transactionId} className="border-b border-gray-100 dark:border-gray-800/60">
                        <td className="py-2 pr-3 font-mono">{t.transactionDate}</td>
                        <td className="py-2 pr-3 font-mono font-semibold text-blue-600 dark:text-blue-400">
                          {t.symbol}
                        </td>
                        <td className="py-2 pr-3">{t.transactionType} ({t.assetType})</td>
                        <td className="py-2 pr-3">{t.owner}</td>
                        <td className="py-2 text-right font-mono font-semibold">{formatCurrency(t.amount)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          </>
        )}
      </div>
    </div>
  );
};
