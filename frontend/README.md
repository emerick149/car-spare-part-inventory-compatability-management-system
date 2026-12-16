# PartsDesk – React Vite Frontend

React 18 + Vite frontend for the Car Spare Parts Inventory & Compatibility Management System.

## Setup

```bash
cd frontend
npm install
npm run dev        # starts on http://localhost:5173 (proxies /api to :8080)
```

## Build

```bash
npm run build      # outputs to src/main/resources/static-react/
```

## Stack

- React 18
- Vite 6
- Vanilla CSS (no external UI library)
- Proxies all `/api/*` calls to Spring Boot on port 8080

## Features

- **Guest**: browse parts and vehicle compatibility
- **Customer**: register, sign in, add to cart, place orders, view own orders
- **Admin**: manage parts, compatibility, view dashboard, manage order status, view customers
