import React from 'react'

export default function Sidebar({ view, onNavigate, user, partsCount }) {
  const isAdmin = user?.role === 'ADMIN'
  const isCustomer = user?.role === 'CUSTOMER'

  const initials = user?.name?.trim().split(/\s+/).slice(0, 2)
    .map(n => n[0]).join('').toUpperCase() || '?'

  return (
    <aside className="sidebar">
      <div className="brand">
        <span className="brand-mark">⚙</span>
        <span className="brand-name">parts<b>desk</b></span>
      </div>

      <div className="workspace-label">WORKSPACE</div>

      <nav className="navigation">
        <button
          className={`nav-link ${view === 'overview' ? 'active' : ''}`}
          onClick={() => onNavigate('overview')}
        >
          <span className="nav-icon">◫</span> Overview
        </button>
        <button
          className={`nav-link ${view === 'inventory' ? 'active' : ''}`}
          onClick={() => onNavigate('inventory')}
        >
          <span className="nav-icon">▤</span> Inventory
          <span className="nav-count">{partsCount || '—'}</span>
        </button>
        <button
          className={`nav-link ${view === 'compatibility' ? 'active' : ''}`}
          onClick={() => onNavigate('compatibility')}
        >
          <span className="nav-icon">⌁</span> Compatibility
        </button>
        {(isAdmin || isCustomer) && (
          <button
            className={`nav-link ${view === 'orders' ? 'active' : ''}`}
            onClick={() => onNavigate('orders')}
          >
            <span className="nav-icon">▣</span>
            {isAdmin ? 'All orders' : 'My orders'}
          </button>
        )}
        {isAdmin && (
          <button
            className={`nav-link ${view === 'customers' ? 'active' : ''}`}
            onClick={() => onNavigate('customers')}
          >
            <span className="nav-icon">♙</span> Customers
          </button>
        )}
      </nav>

      <div className="sidebar-bottom">
        <div className="user-profile">
          <div className="avatar">{initials}</div>
          <div className="user-details">
            <strong>{user?.name || 'Guest'}</strong>
            <span>
              {isAdmin ? 'Administrator' : isCustomer ? 'Customer' : 'Browse as guest'}
            </span>
          </div>
        </div>
      </div>
    </aside>
  )
}
