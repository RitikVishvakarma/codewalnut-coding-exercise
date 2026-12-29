import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from './App.jsx';

describe('App', () => {
  beforeEach(() => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    global.fetch = vi.fn();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
  });

  it('debounces rapid typing and renders formatted USD results', async () => {
    global.fetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        items: [
          { id: 'FIX-001', name: 'Alpha Drill', category: 'TOOLS', priceCents: 10000 },
        ],
        page: 0,
        size: 20,
        total: 1,
        totalPages: 1,
      }),
    });

    render(<App />);

    await waitFor(() => expect(global.fetch).toHaveBeenCalledTimes(1));

    const input = screen.getByLabelText(/product name prefix/i);
    fireEvent.change(input, { target: { value: 'a' } });
    fireEvent.change(input, { target: { value: 'al' } });
    fireEvent.change(input, { target: { value: 'alpha' } });

    expect(global.fetch).toHaveBeenCalledTimes(1);

    await act(async () => {
      vi.advanceTimersByTime(300);
    });

    await waitFor(() => expect(global.fetch).toHaveBeenCalledTimes(2));
    expect(global.fetch.mock.calls[1][0]).toContain('q=alpha');
    expect(await screen.findByText('Alpha Drill')).toBeInTheDocument();
    expect(screen.getByText('$100.00')).toBeInTheDocument();
  });

  it('resets page to 0 when category changes and handles pagination', async () => {
    global.fetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          items: [{ id: 'FIX-001', name: 'Alpha Drill', category: 'TOOLS', priceCents: 10000 }],
          page: 0,
          size: 20,
          total: 25,
          totalPages: 2,
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          items: [{ id: 'FIX-003', name: 'Alpha Driver', category: 'TOOLS', priceCents: 15000 }],
          page: 1,
          size: 20,
          total: 25,
          totalPages: 2,
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          items: [{ id: 'FIX-007', name: 'Alpha Notebook', category: 'OFFICE', priceCents: 850 }],
          page: 0,
          size: 20,
          total: 1,
          totalPages: 1,
        }),
      });

    render(<App />);

    await screen.findByText('Alpha Drill');
    const nextButton = screen.getByRole('button', { name: /next/i });
    fireEvent.click(nextButton);

    await screen.findByText('Alpha Driver');
    expect(global.fetch.mock.calls[1][0]).toContain('page=1');

    const categorySelect = screen.getByLabelText(/category/i);
    fireEvent.change(categorySelect, { target: { value: 'OFFICE' } });

    await screen.findByText('Alpha Notebook');
    expect(global.fetch.mock.calls[2][0]).toContain('category=OFFICE');
    expect(global.fetch.mock.calls[2][0]).toContain('page=0');
  });

  it('clears stale results and displays API error message on failed search', async () => {
    global.fetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          items: [{ id: 'FIX-001', name: 'Alpha Drill', category: 'TOOLS', priceCents: 10000 }],
          page: 0,
          size: 20,
          total: 1,
          totalPages: 1,
        }),
      })
      .mockResolvedValueOnce({
        ok: false,
        status: 400,
        json: async () => ({ message: 'Invalid category' }),
      });

    render(<App />);
    await screen.findByText('Alpha Drill');

    const categorySelect = screen.getByLabelText(/category/i);
    fireEvent.change(categorySelect, { target: { value: 'TOOLS' } });

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid category');
    expect(screen.queryByText('Alpha Drill')).not.toBeInTheDocument();
  });

  it('shows empty state when no active products match', async () => {
    global.fetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        items: [],
        page: 0,
        size: 20,
        total: 0,
        totalPages: 0,
      }),
    });

    render(<App />);
    expect(
      await screen.findByText('No active products match your search.')
    ).toBeInTheDocument();
    expect(screen.getByText('0 matching products')).toBeInTheDocument();
  });

  it('disables Next button at API max page 1000 even when totalPages exceeds 1001', async () => {
    global.fetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        items: [{ id: 'ITEM-20001', name: 'Item 20001', category: 'TOOLS', priceCents: 500 }],
        page: 1000,
        size: 20,
        total: 45006,
        totalPages: 2251,
      }),
    });

    render(<App />);
    await screen.findByText('Item 20001');

    const nextButton = screen.getByRole('button', { name: /next/i });
    expect(nextButton).toBeDisabled();
    expect(screen.getByText(/Page 1001 of 2251/)).toBeInTheDocument();
    expect(screen.getByText(/Max browsable page reached/)).toBeInTheDocument();
  });

  it('ignores delayed older responses so latest query always wins', async () => {
    let resolveSlow;
    const slowPromise = new Promise((resolve) => {
      resolveSlow = resolve;
    });

    global.fetch
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          items: [{ id: 'FIX-001', name: 'Initial Item', category: 'TOOLS', priceCents: 1000 }],
          page: 0,
          size: 20,
          total: 1,
          totalPages: 1,
        }),
      })
      .mockReturnValueOnce(slowPromise)
      .mockResolvedValueOnce({
        ok: true,
        json: async () => ({
          items: [{ id: 'FIX-005', name: 'Latest Fast Item', category: 'ELECTRONICS', priceCents: 2500 }],
          page: 0,
          size: 20,
          total: 1,
          totalPages: 1,
        }),
      });

    render(<App />);
    await screen.findByText('Initial Item');

    const input = screen.getByLabelText(/product name prefix/i);
    fireEvent.change(input, { target: { value: 'slow' } });
    await act(async () => {
      vi.advanceTimersByTime(300);
    });
    await waitFor(() => expect(global.fetch).toHaveBeenCalledTimes(2));

    fireEvent.change(input, { target: { value: 'fast' } });
    await act(async () => {
      vi.advanceTimersByTime(300);
    });
    await waitFor(() => expect(global.fetch).toHaveBeenCalledTimes(3));
    await screen.findByText('Latest Fast Item');

    await act(async () => {
      resolveSlow({
        ok: true,
        json: async () => ({
          items: [{ id: 'STALE-1', name: 'Stale Slow Item', category: 'TOOLS', priceCents: 999 }],
          page: 0,
          size: 20,
          total: 1,
          totalPages: 1,
        }),
      });
    });

    expect(screen.getByText('Latest Fast Item')).toBeInTheDocument();
    expect(screen.queryByText('Stale Slow Item')).not.toBeInTheDocument();
  });
});
