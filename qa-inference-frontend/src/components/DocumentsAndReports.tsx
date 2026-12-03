import React, { useEffect, useState } from 'react';
import {
  BookOpen,
  Download,
  FileText,
  Loader2,
  Search,
  Upload,
} from 'lucide-react';
import {
  askRagQuestion,
  downloadReportPdf,
  fetchDocuments,
  fetchReports,
  generateReport,
  uploadDocumentFile,
} from '../api/wealthClient';
import type { ApiError } from '../types/chat';
import type {
  KnowledgeDocumentItem,
  PortfolioReportResponse,
  RagQueryResponse,
  ReportSummaryItem,
  UserIdentity,
} from '../types/wealth';

interface DocumentsAndReportsProps {
  apiBaseUrl: string;
  currentUser: UserIdentity;
}

export const DocumentsAndReports: React.FC<DocumentsAndReportsProps> = ({
  apiBaseUrl,
  currentUser,
}) => {
  const [documents, setDocuments] = useState<KnowledgeDocumentItem[]>([]);
  const [reports, setReports] = useState<ReportSummaryItem[]>([]);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [docTitle, setDocTitle] = useState('');
  const [docCategory, setDocCategory] = useState('POLICY');
  const [ragQuestion, setRagQuestion] = useState('What are the target asset allocation bands and rebalancing rule?');
  const [ragResponse, setRagResponse] = useState<RagQueryResponse | null>(null);
  const [latestReport, setLatestReport] = useState<PortfolioReportResponse | null>(null);
  const [reportOwner, setReportOwner] = useState(currentUser.defaultOwner || 'Alice');
  const [isWorking, setIsWorking] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    const opts = { baseUrl: apiBaseUrl, user: currentUser };
    Promise.all([fetchDocuments(opts), fetchReports(opts)])
      .then(([docs, rpts]) => {
        if (active) {
          setDocuments(docs);
          setReports(rpts);
          setError(null);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          const apiErr = err as ApiError;
          setError(apiErr.message || 'Failed to load documents and reports.');
        }
      });
    return () => {
      active = false;
    };
  }, [apiBaseUrl, currentUser]);

  const handleUpload = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedFile || isWorking) return;
    setIsWorking(true);
    setError(null);
    const opts = { baseUrl: apiBaseUrl, user: currentUser };
    try {
      await uploadDocumentFile(selectedFile, docTitle, docCategory, opts);
      setSelectedFile(null);
      setDocTitle('');
      setDocuments(await fetchDocuments(opts));
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Document upload failed.');
    } finally {
      setIsWorking(false);
    }
  };

  const handleAskRag = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!ragQuestion.trim() || isWorking) return;
    setIsWorking(true);
    setError(null);
    try {
      const res = await askRagQuestion(ragQuestion, 3, {
        baseUrl: apiBaseUrl,
        user: currentUser,
      });
      setRagResponse(res);
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'RAG query failed.');
    } finally {
      setIsWorking(false);
    }
  };

  const handleGenerateReport = async () => {
    setIsWorking(true);
    setError(null);
    const opts = { baseUrl: apiBaseUrl, user: currentUser };
    const effectiveOwner = currentUser.role === 'ROLE_USER' ? currentUser.defaultOwner : reportOwner;
    try {
      const generated = await generateReport(effectiveOwner, 'Last 12 Months', true, opts);
      setLatestReport(generated);
      setReports(await fetchReports(opts));
    } catch (err: unknown) {
      const apiErr = err as ApiError;
      setError(apiErr.message || 'Report generation failed.');
    } finally {
      setIsWorking(false);
    }
  };

  const handleDownloadPdf = async (reportId: string) => {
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
      setError(apiErr.message || 'PDF download failed.');
    }
  };

  return (
    <div className="flex-1 overflow-y-auto px-4 py-6">
      <div className="max-w-6xl mx-auto space-y-6">
        {error && (
          <div className="p-3.5 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-xs text-red-700 dark:text-red-300">
            {error}
          </div>
        )}

        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* RAG Document Upload & Grounded Q&A */}
          <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs space-y-4">
            <div className="flex items-center gap-2">
              <BookOpen className="w-4 h-4 text-blue-600" />
              <h2 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                Financial Knowledge Base (RAG)
              </h2>
            </div>

            <form onSubmit={handleUpload} className="p-3.5 rounded-xl bg-gray-50 dark:bg-gray-800/70 space-y-2.5 text-xs">
              <div className="font-semibold text-gray-800 dark:text-gray-200">
                Upload PDF, TXT, or Markdown Document
              </div>
              <input
                type="file"
                accept=".pdf,.txt,.md"
                onChange={(e) => setSelectedFile(e.target.files?.[0] || null)}
                className="block w-full text-xs text-gray-600 dark:text-gray-300"
              />
              <div className="flex gap-2">
                <input
                  type="text"
                  value={docTitle}
                  onChange={(e) => setDocTitle(e.target.value)}
                  placeholder="Optional title..."
                  className="flex-1 px-2.5 py-1.5 rounded-lg border border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900"
                />
                <select
                  value={docCategory}
                  onChange={(e) => setDocCategory(e.target.value)}
                  className="px-2.5 py-1.5 rounded-lg border border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900"
                >
                  <option value="POLICY">Policy</option>
                  <option value="MUTUAL_FUND">Mutual Fund</option>
                  <option value="FAQ">FAQ</option>
                  <option value="PRODUCT">Product</option>
                </select>
                <button
                  type="submit"
                  disabled={!selectedFile || isWorking}
                  className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-semibold cursor-pointer"
                >
                  <Upload className="w-3.5 h-3.5" />
                  Upload
                </button>
              </div>
            </form>

            <div>
              <div className="text-[11px] font-semibold uppercase text-gray-500 mb-1.5">
                Accessible Documents ({documents.length})
              </div>
              <div className="space-y-1.5 max-h-40 overflow-y-auto text-xs">
                {documents.map((d) => (
                  <div
                    key={d.documentId}
                    className="flex items-center justify-between px-3 py-2 rounded-lg bg-gray-50 dark:bg-gray-800"
                  >
                    <span className="font-medium text-gray-800 dark:text-gray-200 truncate">{d.title}</span>
                    <span className="font-mono text-[11px] text-gray-500">
                      {d.category} · {d.chunkCount} chunks
                    </span>
                  </div>
                ))}
              </div>
            </div>

            <form onSubmit={handleAskRag} className="space-y-2.5 text-xs pt-2 border-t border-gray-200 dark:border-gray-800">
              <div className="font-semibold text-gray-800 dark:text-gray-200">
                Ask Document-Grounded Question
              </div>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={ragQuestion}
                  onChange={(e) => setRagQuestion(e.target.value)}
                  className="flex-1 px-3 py-2 rounded-xl border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800"
                />
                <button
                  type="submit"
                  disabled={isWorking || !ragQuestion.trim()}
                  className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white font-semibold cursor-pointer"
                >
                  {isWorking ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Search className="w-3.5 h-3.5" />}
                  Ask RAG
                </button>
              </div>

              {ragResponse && (
                <div className="p-3 rounded-xl bg-indigo-50/60 dark:bg-indigo-950/30 border border-indigo-200/70 dark:border-indigo-800/50 space-y-2">
                  <div className="text-gray-900 dark:text-gray-100 whitespace-pre-wrap">{ragResponse.answer}</div>
                  {ragResponse.citations.length > 0 && (
                    <div className="space-y-1 pt-1 border-t border-indigo-200/50 dark:border-indigo-800/40">
                      {ragResponse.citations.map((c) => (
                        <div key={`${c.documentId}-${c.chunkIndex}`} className="text-[11px] text-indigo-700 dark:text-indigo-300">
                          [{c.documentTitle} | Chunk {c.chunkIndex}] (score {c.score})
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              )}
            </form>
          </section>

          {/* AI Reports & Downloadable PDF */}
          <section className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 shadow-xs space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <FileText className="w-4 h-4 text-emerald-600" />
                <h2 className="text-sm font-bold text-gray-900 dark:text-gray-100">
                  Portfolio Performance Reports (PDF)
                </h2>
              </div>

              <div className="flex items-center gap-2 text-xs">
                {currentUser.role !== 'ROLE_USER' && (
                  <select
                    value={reportOwner}
                    onChange={(e) => setReportOwner(e.target.value)}
                    className="px-2.5 py-1.5 rounded-lg border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800"
                  >
                    <option value="Alice">Alice</option>
                    <option value="Bob">Bob</option>
                    <option value="John Doe">John Doe</option>
                    <option value="Sarah">Sarah</option>
                  </select>
                )}
                <button
                  type="button"
                  onClick={handleGenerateReport}
                  disabled={isWorking}
                  className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-semibold cursor-pointer disabled:opacity-50"
                >
                  {isWorking ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <FileText className="w-3.5 h-3.5" />}
                  Generate Report
                </button>
              </div>
            </div>

            {latestReport && (
              <div className="p-3.5 rounded-xl bg-emerald-50/70 dark:bg-emerald-950/30 border border-emerald-200 dark:border-emerald-800/60 text-xs space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-emerald-900 dark:text-emerald-200">{latestReport.title}</span>
                  <button
                    type="button"
                    onClick={() => handleDownloadPdf(latestReport.reportId)}
                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-semibold cursor-pointer"
                  >
                    <Download className="w-3.5 h-3.5" />
                    Download PDF
                  </button>
                </div>
                <p className="text-gray-700 dark:text-gray-300 whitespace-pre-wrap">{latestReport.aiSummary}</p>
              </div>
            )}

            <div className="space-y-2 text-xs">
              <div className="text-[11px] font-semibold uppercase text-gray-500">
                Generated Reports ({reports.length})
              </div>
              {reports.length === 0 ? (
                <p className="text-gray-400">Click "Generate Report" to create a downloadable PDF report.</p>
              ) : (
                reports.map((r) => (
                  <div
                    key={r.reportId}
                    className="flex items-center justify-between gap-2 px-3 py-2.5 rounded-xl bg-gray-50 dark:bg-gray-800"
                  >
                    <div>
                      <div className="font-semibold text-gray-800 dark:text-gray-200">{r.title}</div>
                      <div className="text-[11px] text-gray-500 font-mono">
                        {r.reportId} · Return: {r.returnPct}%
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleDownloadPdf(r.reportId)}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-gray-300 dark:border-gray-600 hover:bg-gray-100 dark:hover:bg-gray-700 text-gray-700 dark:text-gray-200 font-medium cursor-pointer"
                    >
                      <Download className="w-3.5 h-3.5" />
                      PDF
                    </button>
                  </div>
                ))
              )}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
};
