import React, { useState, useEffect } from 'react'

const empty = { name: '', sku: '', category: '', brand: '', quantity: 0, reorderLevel: 5, unitPrice: '', shelfLocation: '', description: '' }

export default function PartDialog({ open, part, onClose, onSave }) {
  const [form, setForm] = useState(empty)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (open) {
      setForm(part ? { ...part } : { ...empty })
      setError('')
    }
  }, [open, part])

  if (!open) return null

  const set = (field) => (e) => setForm(f => ({ ...f, [field]: e.target.value }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      const payload = {
        ...form,
        quantity: Number(form.quantity),
        reorderLevel: Number(form.reorderLevel),
        unitPrice: Number(form.unitPrice),
      }
      await onSave(payload, part?.id)
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="dialog-backdrop" onClick={e => e.target === e.currentTarget && onClose()}>
      <div className="dialog dialog-wide">
        <div className="dialog-header">
          <div>
            <p className="eyebrow">PART DETAILS</p>
            <h2>{part ? 'Edit part' : 'Add a part'}</h2>
          </div>
          <button className="close-btn" onClick={onClose}>×</button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="form-grid">
            <label>Part name <input required maxLength={120} value={form.name} onChange={set('name')} placeholder="e.g. Ceramic brake pad set" /></label>
            <label>SKU <input required maxLength={40} value={form.sku} onChange={set('sku')} placeholder="e.g. BRK-1042" /></label>
            <label>Category <input required maxLength={60} value={form.category} onChange={set('category')} placeholder="e.g. Brakes" /></label>
            <label>Brand <input required maxLength={80} value={form.brand} onChange={set('brand')} placeholder="e.g. Brembo" /></label>
            <label>Quantity <input type="number" min={0} required value={form.quantity} onChange={set('quantity')} /></label>
            <label>Reorder level <input type="number" min={0} required value={form.reorderLevel} onChange={set('reorderLevel')} /></label>
            <label>Unit price ($) <input type="number" min={0} step="0.01" required value={form.unitPrice} onChange={set('unitPrice')} placeholder="0.00" /></label>
            <label>Shelf location <input maxLength={40} value={form.shelfLocation || ''} onChange={set('shelfLocation')} placeholder="e.g. A1-04" /></label>
            <label className="full-width">Description <textarea rows={3} maxLength={500} value={form.description || ''} onChange={set('description')} placeholder="Optional details" /></label>
          </div>
          {error && <p className="form-error">{error}</p>}
          <div className="dialog-actions">
            <button type="button" className="secondary-button" onClick={onClose}>Cancel</button>
            <button type="submit" className="primary-button" disabled={loading}>
              {loading ? 'Saving…' : part ? 'Save changes' : 'Add part'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
