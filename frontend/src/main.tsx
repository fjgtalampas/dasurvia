import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { askAgain } from './api'
import { DayPage } from './DayPage'
import './index.css'

// DEBT-01: US-002 sends people to their own clinic after they sign in.
const sampleClinic = '/clinics/alon-rehab'

const queries = new QueryClient({
  defaultOptions: { queries: { networkMode: 'always', retry: askAgain, retryDelay: 500 } },
})

const root = document.getElementById('root')
if (!root) throw new Error('The page has no #root element')

createRoot(root).render(
  <StrictMode>
    <QueryClientProvider client={queries}>
      <BrowserRouter>
        <Routes>
          <Route path="/clinics/:slug" element={<DayPage />} />
          <Route path="*" element={<Navigate to={sampleClinic} replace />} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
