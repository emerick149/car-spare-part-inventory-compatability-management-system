let csrfToken = ''

async function fetchCsrf() {
  const res = await fetch('/api/auth/csrf', { credentials: 'include' })
  const data = await res.json()
  csrfToken = data.token
}

async function request(url, options = {}) {
  const method = (options.method || 'GET').toUpperCase()
  const headers = { 'Content-Type': 'application/json', ...options.headers }

  if (!['GET', 'HEAD', 'OPTIONS'].includes(method) && csrfToken) {
    headers['X-XSRF-TOKEN'] = csrfToken
  }

  const res = await fetch(url, { ...options, method, headers, credentials: 'include' })

  if (!res.ok) {
    let message = `Request failed (${res.status})`
    try {
      const body = await res.json()
      message = body.detail || body.message || body.error || message
    } catch (_) {}
    throw new Error(message)
  }

  if (res.status === 204) return null
  const text = await res.text()
  return text.trim() ? JSON.parse(text) : null
}

export { fetchCsrf, request }
export const getCsrf = () => csrfToken
export const setCsrf = (token) => { csrfToken = token }
