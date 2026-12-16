import React from 'react'
import { money, formatDate, stockStatus, statusLabel } from '../utils.js'

function StatCard({ label, value, icon, color }) {
  return (
    <article className="stat-card">
      <div className="stat-top">
        <span>{label}</span>
        <span className={`stat-icon ${color}`}>{icon}</span>
      </div>
      <div className="stat-value">{value ?? '—'}</div>
    </article>
  )
}

export default function OverviewView({
  parts, compatibilities, orders, dashboard, adminSummary,
  user, isAdmin, isCustomer,
  onAddToCart, onEditPart, onDeletePart, onNavigate, onAddPart, onSignIn,
}) {
  const recentParts = parts.slice(0, 6)
  const lowStock = parts.filter(p => p.quantity <= p.reorderLevel)

  return (
    <div>
      <div className="page-heading">
        <div>
          <p className="eyebrow">{isAdmin ? 'YOUR BUSINESS AT A GLANCE' : 'PARTS FOR EVERY JOURNEY'}</p>
          <h1>
            {isAdmin
              ? `Welcome, ${user?.name?.split(' ')[0]} ✦`
              : 'Find the right part ✦'}
          </h1>
          <p className="page-subtitle">
            {isAdmin
              ? "Here's what's happening with your inventory today."
              : 'Explore our catalog and find parts that fit your vehicle.'}
          </p>
        </div>
        {isAdmin && (
          <button className="primary-button" onClick={onAddPart}>+ Add a part</button>
        )}
      </div>

      {isAdmin && dashboard && (
        <div className="stats-grid">
          <StatCard label="Total parts" value={dashboard.totalParts} icon="▤" color="indigo" />
          <StatCard label="Units in stock" value={dashboard.totalUnits?.toLocaleString()} icon="▣" color="blue" />
          <StatCard label="Low stock items" value={dashboard.lowStock} icon="⚠" color="amber" />
          <StatCard label="Inventory value" value={money(dashboard.inventoryValue)} icon="$" color="mint" />
          <StatCard label="Customers" value={adminSummary?.customers} icon="♙" color="indigo" />
          <StatCard label="Total orders" value={adminSummary?.orders} icon="▣" color="blue" />
          <StatCard label="New orders" value={adminSummary?.newOrders} icon="⌁" color="amber" />
        </div>
      )}

      {isAdmin && orders.length > 0 && (
        <section className="content-card" style={{ marginBottom: '1.5rem' }}>
          <div className="card-heading">
            <div><h2>Recent orders</h2><p>Latest orders from customers.</p></div>
            <button className="text-button" onClick={() => onNavigate('orders')}>View all →</button>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>ORDER</th><th>CUSTOMER</th><th>DATE</th><th>TOTAL</th><th>STATUS</th></tr>
              </thead>
              <tbody>
                {orders.slice(0, 5).map(o => (
                  <tr key={o.id}>
                    <td>#{o.id}</td>
                    <td>{o.customerName}</td>
                    <td>{formatDate(o.createdAt)}</td>
                    <td>{money(o.total)}</td>
                    <td><span className={`badge ${o.status === 'CANCELLED' ? 'badge-out' : o.status === 'NEW' ? 'badge-low' : 'badge-ok'}`}>{statusLabel(o.status)}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      <section className="content-card">
        <div className="card-heading">
          <div><h2>Parts catalog</h2><p>A quick look at available parts.</p></div>
          <button className="text-button" onClick={() => onNavigate('inventory')}>View all →</button>
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>PART</th><th>CATEGORY</th><th>BRAND</th><th>STOCK</th><th>PRICE</th><th></th></tr>
            </thead>
            <tbody>
              {recentParts.length === 0
                ? <tr><td colSpan={6}><div className="empty-state">No parts in catalog yet.</div></td></tr>
                : recentParts.map(part => {
                  const s = stockStatus(part)
                  return (
                    <tr key={part.id}>
                      <td><strong>{part.name}</strong><br /><small>{part.sku}</small></td>
                      <td><span className="category-pill">{part.category}</span></td>
                      <td>{part.brand}</td>
                      <td><span className={`badge ${s.cls}`}>{part.quantity} — {s.label}</span></td>
                      <td>{money(part.unitPrice)}</td>
                      <td>
                        {isAdmin ? (
                          <div className="row-actions">
                            <button className="row-action" onClick={() => onEditPart(part)}>Edit</button>
                            <button className="row-action delete" onClick={() => onDeletePart(part)}>Delete</button>
                          </div>
                        ) : isCustomer ? (
                          <button className="row-action" disabled={part.quantity < 1} onClick={() => onAddToCart(part.id)}>
                            {part.quantity < 1 ? 'Out of stock' : 'Add to cart'}
                          </button>
                        ) : (
                          <button className="row-action" onClick={onSignIn}>Sign in to order</button>
                        )}
                      </td>
                    </tr>
                  )
                })}
            </tbody>
          </table>
        </div>
      </section>

      {isAdmin && lowStock.length > 0 && (
        <section className="content-card" style={{ marginTop: '1.5rem' }}>
          <div className="card-heading">
            <div><h2>Stock attention</h2><p>Parts at or below reorder level.</p></div>
            <span className="attention-count">{lowStock.length}</span>
          </div>
          <div className="attention-list">
            {lowStock.slice(0, 5).map(p => (
              <div key={p.id} className={`attention-item ${p.quantity === 0 ? 'out' : ''}`}>
                <strong>{p.name}</strong>
                <span>{p.sku} · {p.brand}</span>
                <span className="attention-qty">
                  {p.quantity === 0 ? 'Out of stock' : `${p.quantity} left`}
                </span>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  )
}
