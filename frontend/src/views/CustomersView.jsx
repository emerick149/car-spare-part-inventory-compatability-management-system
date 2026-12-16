import React from 'react'
import { formatDate } from '../utils.js'

export default function CustomersView({ customers }) {
  return (
    <div>
      <div className="page-heading">
        <div>
          <p className="eyebrow">CUSTOMER ACCOUNTS</p>
          <h1>Customers</h1>
          <p className="page-subtitle">Customer accounts and their order activity.</p>
        </div>
      </div>

      <section className="content-card">
        <div className="card-heading">
          <div><h2>Registered customers <span className="heading-count">{customers.length}</span></h2></div>
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>CUSTOMER</th><th>EMAIL</th><th>JOINED</th><th>ORDERS</th></tr>
            </thead>
            <tbody>
              {customers.length === 0
                ? <tr><td colSpan={4}><div className="empty-state">No customers have registered yet.</div></td></tr>
                : customers.map(c => {
                  const initials = c.name.trim().split(/\s+/).slice(0, 2).map(n => n[0]).join('').toUpperCase()
                  return (
                    <tr key={c.id}>
                      <td>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                          <span className="avatar" style={{ width: 32, height: 32, fontSize: '0.8rem' }}>{initials}</span>
                          <strong>{c.name}</strong>
                        </div>
                      </td>
                      <td>{c.email}</td>
                      <td>{formatDate(c.createdAt)}</td>
                      <td>{c.orderCount} order(s)</td>
                    </tr>
                  )
                })}
            </tbody>
          </table>
        </div>
        <div className="table-footer">
          <span>{customers.length} registered customer(s)</span>
        </div>
      </section>
    </div>
  )
}
