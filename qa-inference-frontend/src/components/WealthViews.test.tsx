import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import * as wealthClient from '../api/wealthClient';
import { DEMO_USERS } from '../types/wealth';
import { AgentWorkspace } from './AgentWorkspace';
import { DocumentsAndReports } from './DocumentsAndReports';
import { WealthDashboard } from './WealthDashboard';

describe('Wealth Frontend Views', () => {
  it('renders WealthDashboard KPIs, allocation breakdown, and AI insights', async () => {
    const insSpy = vi.spyOn(wealthClient, 'fetchInsights').mockResolvedValueOnce({
      owner: 'Alice',
      focusArea: 'ALL',
      generatedAt: '2026-12-04T00:00:00Z',
      factualMetrics: {
        totalHoldingsValue: 159965,
        totalCostBasis: 133900,
        unrealizedGain: 26065,
        portfolioReturnPct: 19.47,
        mutualFundCount: 2,
        mutualFundTotalValue: 51840,
        mutualFundReturnPct: 15.2,
        yoySnapshotGrowthPct: 19.55,
        yoyPeriod: '2024 -> 2025',
        assetAllocationPct: { Equity: 81.5, 'Fixed Income': 18.5 },
      },
      observations: [
        {
          category: 'PERFORMANCE',
          severity: 'POSITIVE',
          title: 'Positive Unrealized Gain',
          factualDetail: 'Holdings generated +19.47% over cost basis.',
        },
      ],
      aiInterpretation: 'Alice holds a growth-oriented portfolio.',
      disclaimer: 'All numerical metrics are computed deterministically.',
    });
    const mfSpy = vi.spyOn(wealthClient, 'fetchMutualFunds').mockResolvedValueOnce([]);
    const txnSpy = vi.spyOn(wealthClient, 'fetchTransactions').mockResolvedValueOnce([]);

    render(<WealthDashboard apiBaseUrl="" currentUser={DEMO_USERS[0]} />);

    await waitFor(() => {
      expect(screen.getByText('$159,965.00')).toBeInTheDocument();
    });
    expect(screen.getByText('Positive Unrealized Gain')).toBeInTheDocument();
    expect(screen.getByText('Alice holds a growth-oriented portfolio.')).toBeInTheDocument();

    insSpy.mockRestore();
    mfSpy.mockRestore();
    txnSpy.mockRestore();
  });

  it('runs multi-turn query in AgentWorkspace and shows tool traces', async () => {
    const user = userEvent.setup();
    const listSpy = vi.spyOn(wealthClient, 'fetchConversations').mockResolvedValue([]);
    const getSpy = vi.spyOn(wealthClient, 'fetchConversation').mockResolvedValue({
      sessionId: 'sess-1',
      userId: 'alice',
      title: 'Compare mutual funds',
      createdAt: '2026-12-04T00:00:00Z',
      updatedAt: '2026-12-04T00:00:00Z',
      turns: [],
    });
    const runSpy = vi.spyOn(wealthClient, 'runAgentQuery').mockResolvedValueOnce({
      requestId: 'agt-1',
      sessionId: 'sess-1',
      resolvedQuery: 'Compare mutual funds',
      status: 'SUCCESS',
      actor: 'alice',
      targetOwner: 'Alice',
      plan: { goal: 'Compare', plannerSource: 'DETERMINISTIC_PLANNER', toolCalls: [] },
      traces: [
        {
          stepNumber: 1,
          toolName: 'compareMutualFunds',
          validated: true,
          status: 'COMPLETED',
          executionTimeMs: 2,
          summary: 'Compared 2 mutual fund(s).',
          data: {},
        },
      ],
      verifiedMetrics: { generatedReportId: 'rpt-101' },
      aiExplanation: 'Mutual funds gained 15.20%.',
      disclaimer: 'Informational only.',
    });

    render(<AgentWorkspace apiBaseUrl="" currentUser={DEMO_USERS[0]} />);

    await user.click(screen.getByRole('button', { name: 'Show my portfolio value.' }));

    await waitFor(() => {
      expect(screen.getByText('compareMutualFunds')).toBeInTheDocument();
    });
    expect(screen.getByText('Mutual funds gained 15.20%.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Download PDF \(rpt-101\)/i })).toBeInTheDocument();

    listSpy.mockRestore();
    getSpy.mockRestore();
    runSpy.mockRestore();
  });

  it('asks RAG question and generates report in DocumentsAndReports', async () => {
    const user = userEvent.setup();
    const docsSpy = vi.spyOn(wealthClient, 'fetchDocuments').mockResolvedValue([
      {
        documentId: 'doc-1',
        title: 'Wealth Management Investment Policy Statement',
        category: 'POLICY',
        contentType: 'text/plain',
        owner: 'PUBLIC',
        allowedRoles: ['ROLE_USER'],
        chunkCount: 1,
        uploadedBy: 'system',
        uploadedAt: '2026-12-04T00:00:00Z',
      },
    ]);
    const rptsSpy = vi.spyOn(wealthClient, 'fetchReports').mockResolvedValue([]);
    const ragSpy = vi.spyOn(wealthClient, 'askRagQuestion').mockResolvedValueOnce({
      question: 'Rebalancing rule?',
      answer: 'Rebalancing triggers at 5% drift.',
      grounded: true,
      informationAvailable: true,
      citations: [
        {
          documentId: 'doc-1',
          documentTitle: 'Wealth Management Investment Policy Statement',
          chunkIndex: 1,
          score: 0.91,
          excerpt: '5% drift',
        },
      ],
    });

    render(<DocumentsAndReports apiBaseUrl="" currentUser={DEMO_USERS[0]} />);

    await waitFor(() => {
      expect(screen.getByText('Wealth Management Investment Policy Statement')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: /Ask RAG/i }));

    await waitFor(() => {
      expect(screen.getByText('Rebalancing triggers at 5% drift.')).toBeInTheDocument();
    });

    docsSpy.mockRestore();
    rptsSpy.mockRestore();
    ragSpy.mockRestore();
  });
});
