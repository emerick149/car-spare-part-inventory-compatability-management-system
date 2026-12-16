import React, { useState } from 'react'
import { money } from '../utils.js'

export default function CartDialog({ open, onClose, cart, parts, onCartChange, onCheckout }) {
  const [loading, setLoading] = useState(false)

  if (!open) return null

  const entries = [...cart.entries()]
  const total = entries.reduce((sum, [id, qty]) => {
    const part = parts.find(p => p.id === id)
    return sum + (part ? part.unitPrice * qty : 0)
  }, 0)

  const handleCheckout = async () => {
    setLoading(true)
    try { await onCheckout() }
    finally { setLoading(false) }
  }

  return (
    <div className="dialog-backdrop" onClick={e => e.target === e.currentTarget && onClose()}>
      <div className="dialog">
        <div className="dialog-header">
          <div>
            <p className="eyebrow">YOUR SELECTION</p>
            <h2>Shopping cart</h2>
          </div>
          <button className="close-btn" onClick={onClose}>×</button>
        </div>

        <div className="cart-items">
          {entries.length === 0 ? (
            <p className="empty-state">Your cart is empty.</p>
          ) : entries.map(([id, qty]) => {
            const part = parts.find(p => p.id === id)
            if (!part) return null
            return (
              <div key={id} className="cart-item">
                <div>
                  <strong>{part.name}</strong>
                  <span>{part.sku} · {money(part.unitPrice)} each</span>
                </div>
                <div className="qty-ctrl">
                  <button onClick={() => onCartChange(id, -1)}>−</button>
                  <span>{qty}</span>
                  <button onClick={() => onCartChange(id, 1)}>+</button>
                </div>
                <strong>{money(part.unitPrice * qty)}</strong>
              </div>
            )
          })}
        </div>

        <div className="cart-total">
          <span>Order total</span>
          <strong>{money(total)}</strong>
        </div>

        <p className="auth-note">Placing an order reserves stock. No payment is collected.</p>

        <div className="dialog-actions">
          <button className="secondary-button" onClick={onClose}>Continue shopping</button>
          <button className="primary-button" disabled={entries.length === 0 || loading} onClick={handleCheckout}>
            {loading ? 'Placing order…' : 'Place order'}
          </button>
        </div>
      </div>
    </div>
  )
}
