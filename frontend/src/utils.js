export const money = (value) =>
  new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(Number(value || 0))

export const formatDate = (value) =>
  new Intl.DateTimeFormat('en', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))

export const stockStatus = (part) => {
  if (part.quantity === 0) return { label: 'Out of stock', cls: 'badge-out' }
  if (part.quantity <= part.reorderLevel) return { label: 'Low stock', cls: 'badge-low' }
  return { label: 'In stock', cls: 'badge-ok' }
}

export const statusLabel = (s) =>
  ({ NEW: 'New', CONFIRMED: 'Confirmed', READY: 'Ready', COMPLETED: 'Completed', CANCELLED: 'Cancelled' })[s] || s
