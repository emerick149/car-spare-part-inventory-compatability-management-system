import React, { useState } from 'react'
import { fetchCsrf, request } from '../api.js'

export default function AuthDialog({ open, onClose, onLogin, showToast }) {
  const [mode, setMode] = useState('customer') // customer | admin | register
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const [loginForm, setLoginForm] = useState({ email: '', password: '' })
  const [regForm, setRegForm] = useState({ name: '', email: '', password: '' })

  if (!open) return null

  const isRegister = mode === 'register'
  const isAdmin = mode === 'admin'

  const handleLogin = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      const payload = { ...loginForm, role: isAdmin ? 'ADMIN' : 'CUSTOMER' }
      const user = await request('/api/auth/login', { method: 'POST', body: JSON.stringify(payload) })
      await fetchCsrf()
      onLogin(user)
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  const handleRegister = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      await request('/api/auth/register', { method: 'POST', body: JSON.stringify(regForm) })
      const user = await request('/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email: regForm.email, password: regForm.password }),
      })
      await fetchCsrf()
      onLogin(user)
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="dialog-backdrop" onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className="dialog">
        <div className="dialog-header">
          <div>
            <p className="eyebrow">PARTSDESK ACCOUNT</p>
            <h2>{isRegister ? 'Create account' : isAdmin ? 'Admin sign in' : 'Welcome back'}</h2>
            <p className="dialog-subtitle">
              {isRegister ? 'Create a customer account to place orders.' :
               isAdmin ? 'Sign in with your administrator credentials.' :
               'Sign in to order parts and track purchases.'}
            </p>
          </div>
          <button className="close-btn" onClick={onClose}>×</button>
        </div>

        <div className="auth-tabs">
          <button className={`auth-tab ${mode === 'customer' ? 'active' : ''}`} onClick={() => { setMode('customer'); setError('') }}>Customer</button>
          <button className={`auth-tab ${mode === 'admin' ? 'active' : ''}`} onClick={() => { setMode('admin'); setError('') }}>Admin</button>
          <button className={`auth-tab ${mode === 'register' ? 'active' : ''}`} onClick={() => { setMode('register'); setError('') }}>Register</button>
        </div>

        {!isRegister ? (
          <form onSubmit={handleLogin} className="auth-form">
            <label>
              Email address
              <input type="email" required value={loginForm.email}
                onChange={e => setLoginForm(f => ({ ...f, email: e.target.value }))}
                placeholder="you@example.com" />
            </label>
            <label>
              Password
              <input type="password" required value={loginForm.password}
                onChange={e => setLoginForm(f => ({ ...f, password: e.target.value }))}
                placeholder="Your password" />
            </label>
            {error && <p className="form-error">{error}</p>}
            <button type="submit" className="primary-button" disabled={loading}>
              {loading ? 'Signing in…' : isAdmin ? 'Sign in as administrator' : 'Sign in'}
            </button>
          </form>
        ) : (
          <form onSubmit={handleRegister} className="auth-form">
            <label>
              Full name
              <input required value={regForm.name}
                onChange={e => setRegForm(f => ({ ...f, name: e.target.value }))}
                placeholder="Your name" />
            </label>
            <label>
              Email address
              <input type="email" required value={regForm.email}
                onChange={e => setRegForm(f => ({ ...f, email: e.target.value }))}
                placeholder="you@example.com" />
            </label>
            <label>
              Password <small>(min 10 characters)</small>
              <input type="password" required minLength={10} value={regForm.password}
                onChange={e => setRegForm(f => ({ ...f, password: e.target.value }))}
                placeholder="At least 10 characters" />
            </label>
            {error && <p className="form-error">{error}</p>}
            <button type="submit" className="primary-button" disabled={loading}>
              {loading ? 'Creating account…' : 'Create customer account'}
            </button>
          </form>
        )}
      </div>
    </div>
  )
}
