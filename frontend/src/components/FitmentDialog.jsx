import React, { useState, useEffect } from 'react'

const empty = { partId: '', make: '', model: '', yearFrom: '', yearTo: '', engine: '' }

export default function FitmentDialog({ open, onClose, parts, onSave }) {
  const [form, setForm] = useState(empty)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => { if (open) { setForm(empty); setError('') } }, [open])

  if (!open) return null

  const set = (f) => (e) => setForm(prev => ({ ...prev, [f]: e.target.value }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      await onSave({ ...form, yearFrom: Number(form.yearFrom), yearTo: Number(form.yearTo) })
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="dialog-backdrop" onClick={e => e.target === e.currentTarget && onClose()}>
      <div className="dialog">
        <div className="dialog-header">
          <div>
            <p className="eyebrow">VEHICLE APPLICATION</p>
            <h2>Add compatibility</h2>
          </div>
          <button className="close-btn" onClick={onClose}>×</button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="form-grid">
            <label className="full-width">
              Spare part
              <select required value={form.partId} onChange={set('partId')}>
                <option value="">Choose a part…</option>
                {parts.map(p => <option key={p.id} value={p.id}>{p.name} · {p.sku}</option>)}
              </select>
            </label>
            <label>Make <input required maxLength={60} value={form.make} onChange={set('make')} placeholder="e.g. Toyota" /></label>
            <label>Model <input required maxLength={80} value={form.model} onChange={set('model')} placeholder="e.g. Corolla" /></label>
            <label>Year from <input type="number" min={1900} max={2100} required value={form.yearFrom} onChange={set('yearFrom')} /></label>
            <label>Year to <input type="number" min={1900} max={2100} required value={form.yearTo} onChange={set('yearTo')} /></label>
            <label className="full-width">Engine <input maxLength={80} value={form.engine} onChange={set('engine')} placeholder="e.g. 1.8L" /></label>
          </div>
          {error && <p className="form-error">{error}</p>}
          <div className="dialog-actions">
            <button type="button" className="secondary-button" onClick={onClose}>Cancel</button>
            <button type="submit" className="primary-button" disabled={loading}>
              {loading ? 'Saving…' : 'Save compatibility'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
