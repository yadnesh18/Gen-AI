import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import * as pipelineClient from '../api/pipelineClient';
import type { PipelineExecutionResponse } from '../types/pipeline';
import { PipelineInspector } from './PipelineInspector';

describe('PipelineInspector', () => {
  it('renders all six pipeline stages after running a query', async () => {
    const user = userEvent.setup();
    const mockResponse: PipelineExecutionResponse = {
      normalization: {
        originalQuery: "What's the total portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?",
        normalizedQuery: 'what is the total portfolio value for large cap equity bought after 2024-01-01 owned by alice',
        appliedSteps: ['Converted text to lowercase', 'Expanded English contractions'],
      },
      intentClassification: {
        intent: 'GET_PORTFOLIO_VALUE',
        confidence: 0.96,
        matchedKeywords: ['total portfolio value'],
        rationale: 'Matched cue(s): total portfolio value',
      },
      entityExtraction: {
        assetClass: 'Equity',
        marketCap: 'Large Cap',
        entities: [
          { name: 'Asset Class', value: 'Equity', rawMatch: 'equity' },
          { name: 'Market Cap', value: 'Large Cap', rawMatch: 'large cap' },
        ],
      },
      filterExtraction: {
        purchaseDate: {
          operator: 'AFTER',
          fromDate: '2024-01-01',
          toDate: null,
          rawExpression: 'after 2024-01-01',
        },
        owner: 'Alice',
        filters: [
          { name: 'Purchase Date', value: 'After 2024-01-01', rawMatch: 'after 2024-01-01' },
          { name: 'Owner', value: 'Alice', rawMatch: 'Alice' },
        ],
      },
      structuredRequest: {
        requestId: 'req-12345678',
        intent: 'GET_PORTFOLIO_VALUE',
        entities: { assetClass: 'Equity', marketCap: 'Large Cap' },
        filters: { owner: 'Alice', purchaseDate: { operator: 'AFTER', from: '2024-01-01' } },
        currency: 'USD',
        includeBreakdown: true,
      },
      executionResult: {
        requestId: 'req-12345678',
        status: 'SUCCESS',
        intent: 'GET_PORTFOLIO_VALUE',
        matchedHoldingsCount: 2,
        totalValue: 87325.0,
        totalCostBasis: 74500.0,
        unrealizedGain: 12825.0,
        returnPct: 17.21,
        currency: 'USD',
        summary: 'Matched 2 holding(s) with total market value of $87,325.00 USD.',
        breakdownByAssetClass: { Equity: 100.0 },
        holdings: [
          {
            holdingId: 'HLD-101',
            symbol: 'AAPL',
            name: 'Apple Inc.',
            assetClass: 'Equity',
            marketCap: 'Large Cap',
            owner: 'Alice',
            purchaseDate: '2024-03-15',
            quantity: 150,
            unitPrice: 215.5,
            marketValue: 32325.0,
            costBasis: 27000.0,
            annualReturnPct: 19.72,
          },
        ],
        executionTimeMs: 3,
      },
    };

    const spy = vi.spyOn(pipelineClient, 'runPortfolioPipeline').mockResolvedValueOnce(mockResponse);

    render(<PipelineInspector apiBaseUrl="" />);

    await user.click(screen.getByRole('button', { name: /run pipeline/i }));

    await waitFor(() => {
      expect(screen.getByText('7.1 Text Normalization Output')).toBeInTheDocument();
    });

    expect(screen.getByText('GET_PORTFOLIO_VALUE')).toBeInTheDocument();
    expect(screen.getByText('7.3 Entity Extraction Output')).toBeInTheDocument();
    expect(screen.getByText('7.4 Filter Extraction Output')).toBeInTheDocument();
    expect(screen.getByText('7.5 Structured Execution Request (JSON)')).toBeInTheDocument();
    expect(screen.getByText('7.6 Portfolio Service Execution')).toBeInTheDocument();
    expect(screen.getByText('AAPL')).toBeInTheDocument();

    spy.mockRestore();
  });
});
