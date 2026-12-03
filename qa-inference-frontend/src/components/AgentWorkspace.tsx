import React, { useCallback, useEffect, useState } from 'react';
import {
  Bot,
  CheckCircle2,
  Download,
  Loader2,
  MessageSquarePlus,
  Send,
  ShieldAlert,
  Trash2,
} from 'lucide-react';
import {
  deleteConversation,
  downloadReportPdf,
  fetchConversation,
  fetchConversations,
  runAgentQuery,
} from '../api/wealthClient';
import type { ApiError } from '../types/chat';
import type {
  AgentQueryResponse,
  ConversationDocument,
  UserIdentity,
} from '../types/wealth';

interface AgentWorkspaceProps {
  apiBaseUrl: string;
  currentUser: UserIdentity;
}

const QUICK_AGENT_PROMPTS = [
  'Show my portfolio value.',
  'What about last year?',
  'Compare both.',
  'Compare my mutual fund investments over the last year and generate a performance report.',
];

export const AgentWorkspace: React.FC<AgentWorkspaceProps> = ({
  apiBaseUrl,
  currentUser,
}) => {
  const [sessions, setSessions] = useState<ConversationDocument[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<string>(() => `sess-${currentUser.userId}-1`);
  const [query, setQuery] = useState('');
  const [useLlmPlanner, setUseLlmPlanner] = useState(true);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [latestResponse, setLatestResponse] = useState<AgentQueryResponse | null>(null);
  const [activeConversation, setActiveConversation] = useState<ConversationDocument | null>(null);

  const loadSessions = useCallback(async () => {
    try {
      const list = await fetchConversations({ baseUrl: apiBaseUrl, user: currentUser });
      setSessions(list);
    } catch {
      // Ignore if backend is momentarily offline
    }
  }, [apiBaseUrl, currentUser]);

  useEffect(() => {
    let active = true;
    fetchConversations({ baseUrl: apiBaseUrl, user: currentUser })
      .then((list) => {
        if (active) setSessions(list);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [apiBaseUrl, currentUser]);

  const handleSelectSession = async (sessionId: string) => {
    setActiveSessionId(sessionId);
    setError(null);
    try {
      const doc = await fetchConversation(sessionId, { baseUrl: apiBaseUrl, user: currentUser });
      setActiveConversation(doc);
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Unable to load conversation.');
    }
  };

  const handleNewSession = () => {
    setActiveSessionId(`sess-${currentUser.userId}-${Date.now().toString().slice(-4)}`);
    setActiveConversation(null);
    setLatestResponse(null);
    setError(null);
  };

  const handleDeleteSession = async (sessionId: string) => {
    try {
      await deleteConversation(sessionId, { baseUrl: apiBaseUrl, user: currentUser });
      if (sessionId === activeSessionId) {
        handleNewSession();
      }
      await loadSessions();
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Failed to delete session.');
    }
  };

  const handleSubmit = async (promptText?: string) => {
    const text = (promptText ?? query).trim();
    if (!text || isLoading) return;

    setIsLoading(true);
    setError(null);
    try {
      const res = await runAgentQuery(
        {
          query: text,
          sessionId: activeSessionId,
          useLlmPlanner,
          includeAiExplanation: true,
        },
        { baseUrl: apiBaseUrl, user: currentUser }
      );
      setLatestResponse(res);
      if (!promptText) setQuery('');
      await loadSessions();
      const refreshed = await fetchConversation(activeSessionId, {
        baseUrl: apiBaseUrl,
        user: currentUser,
      }).catch(() => null);
      if (refreshed) setActiveConversation(refreshed);
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Agent execution failed.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleDownloadGeneratedPdf = async (reportId: string) => {
    try {
      const blob = await downloadReportPdf(reportId, { baseUrl: apiBaseUrl, user: currentUser });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `portfolio-report-${reportId}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Failed to download PDF report.');
    }
  };

  const generatedReportId = latestResponse?.verifiedMetrics?.generatedReportId as string | undefined;

  return (
    <div className="flex-1 overflow-hidden flex flex-col md:flex-row max-w-6xl w-full mx-auto px-4 py-4 gap-4">
      {/* Session History Sidebar */}
      <aside className="w-full md:w-64 flex-shrink-0 rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-3 flex flex-col gap-3">
        <button
          type="button"
          onClick={handleNewSession}
          className="w-full inline-flex items-center justify-center gap-2 px-3 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
        >
          <MessageSquarePlus className="w-4 h-4" />
          New Agent Session
        </button>

        <div className="text-[11px] font-semibold uppercase text-gray-400 px-1">
          Sessions ({currentUser.userId})
        </div>

        <div className="flex-1 overflow-y-auto space-y-1.5 max-h-48 md:max-h-none">
          {sessions.length === 0 ? (
            <p className="text-xs text-gray-400 px-1">No saved sessions yet.</p>
          ) : (
            sessions.map((s) => (
              <div
                key={s.sessionId}
                className={`flex items-center justify-between gap-1 px-2.5 py-2 rounded-xl text-xs cursor-pointer ${
                  s.sessionId === activeSessionId
                    ? 'bg-blue-50 dark:bg-blue-950/40 text-blue-700 dark:text-blue-300 font-semibold'
                    : 'hover:bg-gray-100 dark:hover:bg-gray-800 text-gray-700 dark:text-gray-300'
                }`}
              >
                <button
                  type="button"
                  onClick={() => handleSelectSession(s.sessionId)}
                  className="flex-1 text-left truncate cursor-pointer"
                >
                  {s.title || s.sessionId}
                </button>
                <button
                  type="button"
                  onClick={() => handleDeleteSession(s.sessionId)}
                  className="p-1 text-gray-400 hover:text-red-500 cursor-pointer"
                  aria-label="Delete session"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            ))
          )}
        </div>
      </aside>

      {/* Main Agentic Conversation & Execution Trace */}
      <section className="flex-1 flex flex-col rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 overflow-hidden">
        <div className="px-4 py-3 border-b border-gray-200 dark:border-gray-800 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Bot className="w-4 h-4 text-blue-600" />
            <h2 className="text-sm font-bold text-gray-900 dark:text-gray-100">
              Agentic Wealth Assistant
            </h2>
            <span className="text-[11px] font-mono text-gray-400">{activeSessionId}</span>
          </div>

          <label className="inline-flex items-center gap-1.5 text-xs text-gray-600 dark:text-gray-300 cursor-pointer">
            <input
              type="checkbox"
              checked={useLlmPlanner}
              onChange={(e) => setUseLlmPlanner(e.target.checked)}
              className="rounded border-gray-300 text-blue-600"
            />
            LLM Tool Planner
          </label>
        </div>

        <div className="flex-1 overflow-y-auto p-4 space-y-4">
          {/* Quick Multi-Turn Sequence */}
          <div className="flex flex-wrap gap-1.5">
            {QUICK_AGENT_PROMPTS.map((sample) => (
              <button
                key={sample}
                type="button"
                onClick={() => handleSubmit(sample)}
                disabled={isLoading}
                className="px-2.5 py-1 rounded-lg bg-gray-100 dark:bg-gray-800 hover:bg-blue-50 dark:hover:bg-blue-900/30 text-xs text-gray-700 dark:text-gray-300 cursor-pointer"
              >
                {sample}
              </button>
            ))}
          </div>

          {error && (
            <div className="p-3 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-xs text-red-700 dark:text-red-300">
              {error}
            </div>
          )}

          {/* Session Turn History */}
          {activeConversation && activeConversation.turns.length > 0 && (
            <div className="space-y-2.5">
              {activeConversation.turns.map((turn, idx) => (
                <div
                  key={`${turn.timestamp}-${idx}`}
                  className={`p-3 rounded-xl text-xs ${
                    turn.role === 'user'
                      ? 'bg-blue-50/70 dark:bg-blue-950/30 border border-blue-200/60 dark:border-blue-800/50 ml-8'
                      : 'bg-gray-50 dark:bg-gray-800/80 border border-gray-200/60 dark:border-gray-700/60 mr-8'
                  }`}
                >
                  <div className="font-semibold text-[10px] uppercase text-gray-500 mb-1">
                    {turn.role === 'user' ? `You (${currentUser.userId})` : 'Wealth Agent'}
                  </div>
                  <div className="text-gray-900 dark:text-gray-100 whitespace-pre-wrap">{turn.content}</div>
                  {turn.resolvedQuery && turn.resolvedQuery !== turn.content && (
                    <div className="mt-1 text-[11px] font-mono text-indigo-600 dark:text-indigo-400">
                      Context resolved: {turn.resolvedQuery}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}

          {/* Latest Controlled Tool Execution Trace */}
          {latestResponse && (
            <div className="rounded-xl border border-gray-200 dark:border-gray-800 bg-gray-50/80 dark:bg-gray-950/40 p-4 space-y-3 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="font-bold text-gray-900 dark:text-gray-100">
                  Execution Plan ({latestResponse.plan.plannerSource})
                </div>
                {generatedReportId && (
                  <button
                    type="button"
                    onClick={() => handleDownloadGeneratedPdf(generatedReportId)}
                    className="inline-flex items-center gap-1.5 px-3 py-1 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-semibold cursor-pointer"
                  >
                    <Download className="w-3.5 h-3.5" />
                    Download PDF ({generatedReportId})
                  </button>
                )}
              </div>

              <div className="space-y-1.5">
                {latestResponse.traces.map((trace) => (
                  <div
                    key={`${trace.stepNumber}-${trace.toolName}`}
                    className="flex items-center justify-between gap-2 px-3 py-2 rounded-lg bg-white dark:bg-gray-900 border border-gray-200/70 dark:border-gray-800"
                  >
                    <div className="flex items-center gap-2">
                      {trace.validated ? (
                        <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500" />
                      ) : (
                        <ShieldAlert className="w-3.5 h-3.5 text-red-500" />
                      )}
                      <span className="font-mono font-semibold">{trace.toolName}</span>
                      <span className="text-gray-500">{trace.summary}</span>
                    </div>
                    <span className="font-mono text-[11px] text-gray-400">{trace.executionTimeMs} ms</span>
                  </div>
                ))}
              </div>

              <div className="p-3 rounded-lg bg-indigo-50/70 dark:bg-indigo-950/30 text-gray-800 dark:text-gray-200 whitespace-pre-wrap">
                {latestResponse.aiExplanation}
              </div>
            </div>
          )}
        </div>

        {/* Input Form */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            handleSubmit();
          }}
          className="p-3 border-t border-gray-200 dark:border-gray-800 flex gap-2"
        >
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Ask a multi-step or follow-up wealth question..."
            className="flex-1 px-3.5 py-2 rounded-xl border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800 text-sm text-gray-900 dark:text-gray-100 focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
          <button
            type="submit"
            disabled={isLoading || !query.trim()}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-semibold cursor-pointer"
          >
            {isLoading ? <Loader2 className="w-4 h-4 animate-spin" /> : <Send className="w-4 h-4" />}
            Send
          </button>
        </form>
      </section>
    </div>
  );
};
