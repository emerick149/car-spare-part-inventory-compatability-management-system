import React, { useState } from 'react'

export default function CompatibilityView({ compatibilities, isAdmin, onDeleteFitment, onAddFitment }) {
  const [search, setSearch] = useState('')

  const filtered = compatibilities.filter(item => {
    const q = search.toLowerCase()
    return !q || [item.make, item.model, item.partName, item.sku].some(v => v?.toLowerCase().includes(q))
  })

  return (
    <div>
      <div className="page-heading">
        <div>
          <p className="eyebrow">VEHICLE FITMENTS</p>
          <h1>Compatibility</h1>
          <p className="page-subtitle">Know exactly which parts fit which vehicles.</p>
        </div>
        {isAdmin && <button className="primary-button" onClick={onAddFitment}>+ Add compatibility</button>}
      </div>

      <section className="content-card">
        <div className="card-heading">
          <div><h2>Vehicle compatibility <span className="heading-count">{compatibilities.length}</span></h2></div>
        </div>

        <div className="table-toolbar">
          <label className="search-box">
            🔍
            <input
              type="search" placeholder="Search make, model, or part…"
              value={search} onChange={e => setSearch(e.target.value)}
            />
          </label>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>VEHICLE</th><th>YEARS</th><th>ENGINE</th><th>PART</th><th>SKU</th>{isAdmin && <th></th>}</tr>
            </thead>
            <tbody>
              {filtered.length === 0
                ? <tr><td colSpan={isAdmin ? 6 : 5}><div className="empty-state">No compatibility records found.</div></td></tr>
                : filtered.map(item => (
                  <tr key={item.id}>
                    <td><strong>{item.make} {item.model}</strong></td>
                    <td>{item.yearFrom}–{item.yearTo}</td>
                    <td>{item.engine || '—'}</td>
                    <td>{item.partName}</td>
                    <td><span className="category-pill">{item.sku}</span></td>
                    {isAdmin && (
                      <td>
                        <button className="row-action delete" onClick={() => onDeleteFitment(item)}>Remove</button>
                      </td>
                    )}
                  </tr>
                ))}
            </tbody>
          </table>
        </div>
        <div className="table-footer">
          <span>Showing {filtered.length} of {compatibilities.length} fitments</span>
        </div>
      </section>
    </div>
  )
}
