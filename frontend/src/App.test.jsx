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

  it('displays API error message on failed search', async () => {
    global.fetch.mockResolvedValue({
      ok: false,
      status: 400,
      json: async () => ({ message: 'Invalid category' }),
    });

    render(<App />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid category');
  });
});
