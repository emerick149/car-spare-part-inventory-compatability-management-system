import React, { useEffect, useState } from 'react'

export default function Toast({ message, error, key: triggerKey }) {
  const [visible, setVisible] = useState(false)

  useEffect(() => {
    if (!message) return
    setVisible(true)
    const t = setTimeout(() => setVisible(false), 3200)
    return () => clearTimeout(t)
  }, [triggerKey, message])

  if (!visible) return null

  return (
    <div className={`toast ${error ? 'toast-error' : 'toast-success'}`}>
      {message}
    </div>
  )
}
