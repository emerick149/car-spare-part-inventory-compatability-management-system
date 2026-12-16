import React, { useState } from 'react'
import { money, stockStatus } from '../utils.js'

export default function InventoryView({ parts, isAdmin, isCustomer, onAddToCart, onEditPart, onDeletePart, onAddPart, onSignIn }) {
  const [search, setSearch] = useState('')
  const [category, setCategory] = useState('')
  const [stock, setStock] = useState('')

  const categories = [...new Set(parts.map(p => p.category))].sort()

  const filtered = parts.filter(p => {
    const q = search.toLowerCase()
    const matchSearch = !q || [p.name, p.sku, p.brand, p.category].some(v => v?.toLowerCase().includes(q))
    const matchCat = !category || p.category === category
    const matchStock = !stock
      || (stock === 'out' && p.quantity === 0)
      || (stock === 'low' && p.quantity > 0 && p.quantity <= p.reorderLevel)
      || (stock === 'healthy' && p.quantity > p.reorderLevel)
    return matchSearch && matchCat && matchStock
  })

  return (
    <div>
      <div className="page-heading">
        <div>
          <p className="eyebrow">PARTS CATALOG</p>
          <h1>Inventory</h1>
          <p className="page-subtitle">
            {isAdmin ? 'Manage parts, stock levels, and storage locations.' : 'Browse available parts, prices, and stock levels.'}
          </p>
        </div>
        {isAdmin && <button className="primary-button" onClick={onAddPart}>+ Add a part</button>}
      </div>

      <section className="content-card">
        <div className="card-heading">
          <div><h2>All parts <span className="heading-count">{parts.length}</span></h2></div>
        </div>

        <div className="table-toolbar">
          <label className="search-box">
            🔍
            <input
              type="search" placeholder="Search by name, SKU, or brand…"
              value={search} onChange={e => setSearch(e.target.value)}
            />
          </label>
          <select className="select-filter" value={category} onChange={e => setCategory(e.target.value)}>
            <option value="">All categories</option>
            {categories.map(c => <option key={c} value={c}>{c}</option>)}
          </select>
          <select className="select-filter" value={stock} onChange={e => setStock(e.target.value)}>
            <option value="">All stock levels</option>
            <option value="low">Low stock</option>
            <option value="out">Out of stock</option>
            <option value="healthy">In stock</option>
          </select>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>PART</th><th>CATEGORY</th><th>BRAND</th><th>STOCK</th><th>PRICE</th><th>LOCATION</th><th></th></tr>
            </thead>
            <tbody>
              {filtered.length === 0
                ? <tr><td colSpan={7}><div className="empty-state">No parts match your filters.</div></td></tr>
                : filtered.map(part => {
                  const s = stockStatus(part)
                  return (
                    <tr key={part.id}>
                      <td><strong>{part.name}</strong><br /><small>{part.sku}</small></td>
                      <td><span className="category-pill">{part.category}</span></td>
                      <td>{part.brand}</td>
                      <td>
                        <span className={`badge ${s.cls}`}>{part.quantity}</span>
                        <span className={`badge ${s.cls}`} style={{ marginLeft: 4 }}>{s.label}</span>
                      </td>
                      <td>{money(part.unitPrice)}</td>
                      <td>{part.shelfLocation || '—'}</td>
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
                          <button className="row-action" onClick={onSignIn}>Sign in</button>
                        )}
                      </td>
                    </tr>
                  )
                })}
            </tbody>
          </table>
        </div>
        <div className="table-footer">
          <span>Showing {filtered.length} of {parts.length} parts</span>
        </div>
      </section>
    </div>
  )
}
