import React, { useState, useEffect, useCallback } from 'react'
import { fetchCsrf, request } from './api.js'
import Sidebar from './components/Sidebar.jsx'
import Topbar from './components/Topbar.jsx'
import OverviewView from './views/OverviewView.jsx'
import InventoryView from './views/InventoryView.jsx'
import CompatibilityView from './views/CompatibilityView.jsx'
import OrdersView from './views/OrdersView.jsx'
import CustomersView from './views/CustomersView.jsx'
import AuthDialog from './components/AuthDialog.jsx'
import PartDialog from './components/PartDialog.jsx'
import CartDialog from './components/CartDialog.jsx'
import FitmentDialog from './components/FitmentDialog.jsx'
import Toast from './components/Toast.jsx'

export default function App() {
  const [user, setUser] = useState(null)
  const [view, setView] = useState('overview')
  const [parts, setParts] = useState([])
  const [compatibilities, setCompatibilities] = useState([])
  const [orders, setOrders] = useState([])
  const [customers, setCustomers] = useState([])
  const [dashboard, setDashboard] = useState(null)
  const [adminSummary, setAdminSummary] = useState(null)
  const [cart, setCart] = useState(new Map())
  const [toast, setToast] = useState({ message: '', error: false, key: 0 })
  const [authOpen, setAuthOpen] = useState(false)
  const [partDialogOpen, setPartDialogOpen] = useState(false)
  const [editingPart, setEditingPart] = useState(null)
  const [cartOpen, setCartOpen] = useState(false)
  const [fitmentOpen, setFitmentOpen] = useState(false)

  const showToast = useCallback((message, error = false) => {
    setToast(t => ({ message, error, key: t.key + 1 }))
  }, [])

  const isAdmin = user?.role === 'ADMIN'
  const isCustomer = user?.role === 'CUSTOMER'

  const refresh = useCallback(async () => {
    try {
      const [partsData, compData] = await Promise.all([
        request('/api/parts'),
        request('/api/compatibility'),
      ])
      setParts(partsData)
      setCompatibilities(compData)

      if (user?.role === 'ADMIN') {
        const [dash, summary, ordersData] = await Promise.all([
          request('/api/dashboard'),
          request('/api/admin/summary'),
          request('/api/orders'),
        ])
        setDashboard(dash)
        setAdminSummary(summary)
        setOrders(ordersData)
      }
    } catch (e) {
      showToast(`Failed to load data: ${e.message}`, true)
    }
  }, [user, showToast])

  const loadOrders = useCallback(async () => {
    try {
      const data = await request('/api/orders')
      setOrders(data)
    } catch (e) {
      showToast(`Failed to load orders: ${e.message}`, true)
    }
  }, [showToast])

  const loadCustomers = useCallback(async () => {
    try {
      const data = await request('/api/admin/customers')
      setCustomers(data)
    } catch (e) {
      showToast(`Failed to load customers: ${e.message}`, true)
    }
  }, [showToast])

  useEffect(() => {
    fetchCsrf().then(() => {
      request('/api/auth/me').then(me => {
        if (me?.authenticated) setUser(me)
      }).catch(() => {})
    })
  }, [])

  useEffect(() => {
    if (user !== undefined) refresh()
  }, [user, refresh])

  const handleNavigate = (v) => {
    setView(v)
    if (v === 'orders') loadOrders()
    if (v === 'customers') loadCustomers()
  }

  const handleLogin = (userData) => {
    setUser(userData)
    setAuthOpen(false)
    showToast(`Welcome, ${userData.name.split(' ')[0]}!`)
  }

  const handleLogout = async () => {
    try {
      await fetchCsrf()
      await request('/api/auth/logout', { method: 'POST' })
      setUser(null)
      setCart(new Map())
      setOrders([])
      setDashboard(null)
      setAdminSummary(null)
      setView('overview')
      await fetchCsrf()
      showToast('You have signed out.')
    } catch (e) {
      showToast(`Sign out failed: ${e.message}`, true)
    }
  }

  const handleAddToCart = (partId) => {
    const part = parts.find(p => p.id === partId)
    if (!part || part.quantity === 0) {
      showToast('This part is out of stock.', true)
      return
    }
    setCart(prev => {
      const next = new Map(prev)
      const qty = (next.get(partId) || 0) + 1
      if (qty > part.quantity) {
        showToast(`Only ${part.quantity} unit(s) available.`, true)
        return prev
      }
      next.set(partId, qty)
      showToast(`${part.name} added to cart.`)
      return next
    })
  }

  const handleCartChange = (partId, delta) => {
    const part = parts.find(p => p.id === partId)
    setCart(prev => {
      const next = new Map(prev)
      const qty = (next.get(partId) || 0) + delta
      if (qty <= 0) next.delete(partId)
      else if (part && qty <= part.quantity) next.set(partId, qty)
      else showToast(`Only ${part?.quantity || 0} unit(s) available.`, true)
      return next
    })
  }

  const handleCheckout = async () => {
    const items = [...cart.entries()].map(([partId, quantity]) => ({ partId, quantity }))
    try {
      await request('/api/orders', { method: 'POST', body: JSON.stringify({ items }) })
      setCart(new Map())
      setCartOpen(false)
      showToast('Your order has been placed!')
      await refresh()
      handleNavigate('orders')
    } catch (e) {
      showToast(e.message, true)
    }
  }

  const handleSavePart = async (payload, id) => {
    try {
      await request(id ? `/api/parts/${id}` : '/api/parts', {
        method: id ? 'PUT' : 'POST',
        body: JSON.stringify(payload),
      })
      setPartDialogOpen(false)
      setEditingPart(null)
      showToast(id ? 'Part updated.' : 'Part added.')
      await refresh()
    } catch (e) {
      throw e
    }
  }

  const handleDeletePart = async (part) => {
    if (!window.confirm(`Delete "${part.name}"? This cannot be undone.`)) return
    try {
      await request(`/api/parts/${part.id}`, { method: 'DELETE' })
      showToast('Part deleted.')
      await refresh()
    } catch (e) {
      showToast(e.message, true)
    }
  }

  const handleSaveFitment = async (payload) => {
    try {
      await request(`/api/parts/${payload.partId}/compatibility`, {
        method: 'POST',
        body: JSON.stringify(payload),
      })
      setFitmentOpen(false)
      showToast('Vehicle compatibility added.')
      await refresh()
    } catch (e) {
      throw e
    }
  }

  const handleDeleteFitment = async (fitment) => {
    if (!window.confirm(`Remove ${fitment.make} ${fitment.model} compatibility?`)) return
    try {
      await request(`/api/compatibility/${fitment.id}`, { method: 'DELETE' })
      showToast('Compatibility removed.')
      await refresh()
    } catch (e) {
      showToast(e.message, true)
    }
  }

  const handleUpdateOrderStatus = async (orderId, status) => {
    try {
      await request(`/api/admin/orders/${orderId}`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      })
      showToast(`Order #${orderId} updated.`)
      await loadOrders()
      await refresh()
    } catch (e) {
      showToast(e.message, true)
      await loadOrders()
    }
  }

  const openAddPart = () => { setEditingPart(null); setPartDialogOpen(true) }
  const openEditPart = (part) => { setEditingPart(part); setPartDialogOpen(true) }

  const cartCount = [...cart.values()].reduce((s, q) => s + q, 0)

  const viewProps = {
    parts, compatibilities, orders, customers, dashboard, adminSummary,
    user, isAdmin, isCustomer,
    cart, cartCount,
    onAddToCart: handleAddToCart,
    onEditPart: openEditPart,
    onDeletePart: handleDeletePart,
    onDeleteFitment: handleDeleteFitment,
    onUpdateOrderStatus: handleUpdateOrderStatus,
    onNavigate: handleNavigate,
    onAddPart: openAddPart,
    onAddFitment: () => setFitmentOpen(true),
    onOpenCart: () => setCartOpen(true),
    onSignIn: () => setAuthOpen(true),
  }

  return (
    <div className="app-shell">
      <Sidebar view={view} onNavigate={handleNavigate} user={user} partsCount={parts.length} />
      <main className="main-content">
        <Topbar
          view={view}
          user={user}
          cartCount={cartCount}
          isCustomer={isCustomer}
          onOpenCart={() => setCartOpen(true)}
          onOpenAuth={() => setAuthOpen(true)}
          onLogout={handleLogout}
        />
        <div className="page-content">
          {view === 'overview' && <OverviewView {...viewProps} />}
          {view === 'inventory' && <InventoryView {...viewProps} />}
          {view === 'compatibility' && <CompatibilityView {...viewProps} />}
          {view === 'orders' && <OrdersView {...viewProps} />}
          {view === 'customers' && isAdmin && <CustomersView {...viewProps} />}
          <footer className="page-footer">
            <span>PartsDesk · Car Spare Parts Inventory System</span>
            <span>React + Vite + Spring Boot</span>
          </footer>
        </div>
      </main>

      <AuthDialog open={authOpen} onClose={() => setAuthOpen(false)} onLogin={handleLogin} showToast={showToast} />
      <PartDialog open={partDialogOpen} part={editingPart} onClose={() => { setPartDialogOpen(false); setEditingPart(null) }} onSave={handleSavePart} />
      <CartDialog open={cartOpen} onClose={() => setCartOpen(false)} cart={cart} parts={parts} onCartChange={handleCartChange} onCheckout={handleCheckout} />
      <FitmentDialog open={fitmentOpen} onClose={() => setFitmentOpen(false)} parts={parts} onSave={handleSaveFitment} />
      <Toast message={toast.message} error={toast.error} key={toast.key} />
    </div>
  )
}
