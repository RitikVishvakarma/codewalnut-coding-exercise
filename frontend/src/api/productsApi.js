export async function searchProducts({ q = '', category = '', page = 0, size = 20 }, signal) {
  const params = new URLSearchParams({
    q,
    category,
    page: String(page),
    size: String(size),
  });

  const response = await fetch(`/api/products/search?${params.toString()}`, {
    method: 'GET',
    headers: {
      Accept: 'application/json',
    },
    signal,
  });

  if (!response.ok) {
    let message = `Search failed with status ${response.status}`;
    try {
      const errorBody = await response.json();
      if (errorBody && errorBody.message) {
        message = errorBody.message;
      }
    } catch {
      // Ignore JSON parse errors on non-JSON error bodies
    }
    throw new Error(message);
  }

  return response.json();
}
