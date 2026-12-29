import { useEffect, useRef, useState } from 'react';
import { searchProducts } from './api/productsApi.js';

const CATEGORIES = [
  { value: '', label: 'All Categories' },
  { value: 'TOOLS', label: 'TOOLS' },
  { value: 'OFFICE', label: 'OFFICE' },
  { value: 'ELECTRONICS', label: 'ELECTRONICS' },
];

const PAGE_SIZE = 20;
const MAX_PAGE = 1000;
const DEBOUNCE_MS = 300;

const EMPTY_RESULTS = {
  items: [],
  page: 0,
  size: PAGE_SIZE,
  total: 0,
  totalPages: 0,
};

const usdFormatter = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
});

export function formatPriceUsd(priceCents) {
  return usdFormatter.format(priceCents / 100);
}

export default function App() {
  const [queryInput, setQueryInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(0);

  const [results, setResults] = useState(EMPTY_RESULTS);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const requestIdRef = useRef(0);

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedQuery((prev) => {
        if (prev !== queryInput) {
          setPage(0);
        }
        return queryInput;
      });
    }, DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [queryInput]);

  useEffect(() => {
    const controller = new AbortController();
    const currentRequestId = ++requestIdRef.current;

    setLoading(true);
    setError('');
    setResults((prev) => ({ ...prev, items: [] }));

    searchProducts(
      { q: debouncedQuery, category, page, size: PAGE_SIZE },
      controller.signal
    )
      .then((data) => {
        if (requestIdRef.current !== currentRequestId) {
          return;
        }
        setResults(data);
        setLoading(false);
      })
      .catch((err) => {
        if (err.name === 'AbortError' || requestIdRef.current !== currentRequestId) {
          return;
        }
        setResults(EMPTY_RESULTS);
        setError(err.message || 'Unable to load products.');
        setLoading(false);
      });

    return () => controller.abort();
  }, [debouncedQuery, category, page]);

  const handleCategoryChange = (event) => {
    setCategory(event.target.value);
    setPage(0);
  };

  const effectiveMaxPage =
    results.totalPages > 0 ? Math.min(results.totalPages - 1, MAX_PAGE) : 0;
  const hasPrevious = results.page > 0;
  const hasNext = results.totalPages > 0 && results.page < effectiveMaxPage;
  const isAtApiPageCap =
    results.totalPages - 1 > MAX_PAGE && results.page >= MAX_PAGE;

  return (
    <main className="container py-4 searchhub-container">
      <header className="mb-4">
        <h1 className="h3 mb-1">SearchHub Product Catalog</h1>
        <p className="text-muted mb-0">
          Search active inventory by name prefix and category.
        </p>
      </header>

      <section className="card shadow-sm mb-4" aria-label="Search filters">
        <div className="card-body">
          <form
            className="row g-3 align-items-end"
            onSubmit={(event) => event.preventDefault()}
          >
            <div className="col-12 col-md-7">
              <label htmlFor="search-query" className="form-label fw-semibold">
                Product Name Prefix
              </label>
              <input
                id="search-query"
                type="search"
                className="form-control"
                placeholder="e.g. Alpha, A+B, Item 000"
                maxLength={80}
                value={queryInput}
                onChange={(event) => setQueryInput(event.target.value)}
              />
            </div>

            <div className="col-12 col-md-5">
              <label htmlFor="category-filter" className="form-label fw-semibold">
                Category
              </label>
              <select
                id="category-filter"
                className="form-select"
                value={category}
                onChange={handleCategoryChange}
              >
                {CATEGORIES.map((option) => (
                  <option key={option.value || 'ALL'} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </div>
          </form>
        </div>
      </section>

      {error && (
        <div className="alert alert-danger" role="alert">
          {error}
        </div>
      )}

      <section className="card shadow-sm" aria-label="Search results">
        <div className="card-header bg-white d-flex justify-content-between align-items-center py-3">
          <span className="fw-semibold" aria-live="polite">
            {loading
              ? 'Searching catalog...'
              : error
                ? 'Search failed'
                : `${results.total.toLocaleString()} matching ${
                    results.total === 1 ? 'product' : 'products'
                  }`}
          </span>
          {loading && (
            <div
              className="spinner-border spinner-border-sm text-primary"
              role="status"
              aria-label="Loading"
            />
          )}
        </div>

        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0">
            <thead className="table-light">
              <tr>
                <th scope="col">ID</th>
                <th scope="col">Name</th>
                <th scope="col">Category</th>
                <th scope="col" className="text-end">
                  Price
                </th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={4} className="text-center text-muted py-4">
                    Loading products...
                  </td>
                </tr>
              ) : results.items.length === 0 ? (
                <tr>
                  <td colSpan={4} className="text-center text-muted py-4">
                    No active products match your search.
                  </td>
                </tr>
              ) : (
                results.items.map((product) => (
                  <tr key={product.id}>
                    <td className="product-id-cell text-muted">{product.id}</td>
                    <td className="fw-medium">{product.name}</td>
                    <td>
                      <span className="badge text-bg-secondary">
                        {product.category}
                      </span>
                    </td>
                    <td className="text-end">
                      {formatPriceUsd(product.priceCents)}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="card-footer bg-white d-flex flex-wrap justify-content-between align-items-center gap-2 py-3">
          <span className="text-muted small">
            {results.totalPages > 0
              ? `Page ${results.page + 1} of ${results.totalPages}`
              : 'Page 0 of 0'}
            {isAtApiPageCap &&
              ' (Max browsable page reached — refine search to narrow results)'}
          </span>

          <div className="btn-group" role="group" aria-label="Pagination">
            <button
              type="button"
              className="btn btn-outline-primary btn-sm"
              disabled={loading || !hasPrevious}
              onClick={() => setPage((prev) => Math.max(0, prev - 1))}
            >
              Previous
            </button>
            <button
              type="button"
              className="btn btn-outline-primary btn-sm"
              disabled={loading || !hasNext}
              onClick={() => setPage((prev) => Math.min(MAX_PAGE, prev + 1))}
            >
              Next
            </button>
          </div>
        </div>
      </section>
    </main>
  );
}
