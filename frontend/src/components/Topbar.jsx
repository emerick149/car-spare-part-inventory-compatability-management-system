import React from 'react'

const viewLabels = {
  overview: 'Overview',
  inventory: 'Inventory',
  compatibility: 'Compatibility',
  orders: 'Orders',
  customers: 'Customers',
}

export default function Topbar({ view, user, cartCount, isCustomer, onOpenCart, onOpenAuth, onLogout }) {
  const initials = user?.name?.trim().split(/\s+/).slice(0, 2)
    .map(n => n[0]).join('').toUpperCase() || ''

  return (
    <header className="topbar">
      <div className="breadcrumbs">
        <span>Workspace</span>
        <span className="crumb-sep">/</span>
        <strong>{viewLabels[view] || view}</strong>
      </div>
      <div className="topbar-actions">
        {isCustomer && (
          <button className="cart-button" onClick={onOpenCart}>
            🛒 Cart <b className="cart-badge">{cartCount}</b>
          </button>
        )}
        {!user && (
          <button className="secondary-button" onClick={onOpenAuth}>Sign in</button>
        )}
        {user && (
          <>
            <div className="top-avatar" title={user.name}>{initials}</div>
            <button className="secondary-button" onClick={onLogout}>Sign out</button>
          </>
        )}
      </div>
    </header>
  )
}
