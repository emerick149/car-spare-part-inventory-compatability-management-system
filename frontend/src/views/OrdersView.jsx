import React from 'react'
import { money, formatDate, statusLabel } from '../utils.js'

const NEXT = {
  NEW: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['READY', 'CANCELLED'],
  READY: ['COMPLETED', 'CANCELLED'],
  COMPLETED: [],
  CANCELLED: [],
}

export default function OrdersView({ orders, isAdmin, onUpdateOrderStatus }) {
  return (
    <div>
      <div className="page-heading">
        <div>
          <p className="eyebrow">ORDER ACTIVITY</p>
          <h1>{isAdmin ? 'All orders' : 'My orders'}</h1>
          <p className="page-subtitle">
            {isAdmin ? 'Review and update order fulfilment status.' : 'Track the status of your orders.'}
          </p>
        </div>
      </div>

      <section className="content-card">
        <div className="card-heading">
          <div><h2>Order history <span className="heading-count">{orders.length}</span></h2></div>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ORDER</th>
                {isAdmin && <th>CUSTOMER</th>}
                <th>DATE</th>
                <th>ITEMS</th>
                <th>TOTAL</th>
                <th>STATUS</th>
                {isAdmin && <th>UPDATE</th>}
              </tr>
            </thead>
            <tbody>
              {orders.length === 0
                ? <tr><td colSpan={isAdmin ? 7 : 5}><div className="empty-state">No orders yet.</div></td></tr>
                : orders.map(order => {
                  const next = NEXT[order.status] || []
                  const terminal = next.length === 0
                  return (
                    <tr key={order.id}>
                      <td>#{order.id}</td>
                      {isAdmin && (
                        <td>
                          <strong>{order.customerName}</strong><br />
                          <small>{order.customerEmail}</small>
                        </td>
                      )}
                      <td>{formatDate(order.createdAt)}</td>
                      <td className="order-lines">
                        {order.items.map(i => `${i.partName} × ${i.quantity}`).join(', ')}
                      </td>
                      <td>{money(order.total)}</td>
                      <td>
                        <span className={`badge ${order.status === 'CANCELLED' ? 'badge-out' : order.status === 'NEW' ? 'badge-low' : 'badge-ok'}`}>
                          {statusLabel(order.status)}
                        </span>
                      </td>
                      {isAdmin && (
                        <td>
                          <select
                            className="select-filter"
                            disabled={terminal}
                            value={order.status}
                            onChange={e => onUpdateOrderStatus(order.id, e.target.value)}
                          >
                            <option value={order.status}>{statusLabel(order.status)}</option>
                            {next.map(s => <option key={s} value={s}>{statusLabel(s)}</option>)}
                          </select>
                        </td>
                      )}
                    </tr>
                  )
                })}
            </tbody>
          </table>
        </div>
        <div className="table-footer">
          <span>{orders.length} order(s)</span>
        </div>
      </section>
    </div>
  )
}
