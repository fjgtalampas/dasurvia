import { useEffect, useState } from 'react'
import { text } from './text'

type ServerState = 'checking' | 'up' | 'down'

/** A first page that proves the page and the app work together. Checkpoint 4 replaces it with the day list. */
export function App() {
  const [server, setServer] = useState<ServerState>('checking')

  useEffect(() => {
    const request = new AbortController()
    fetch('/actuator/health', { signal: request.signal })
      .then((response) => setServer(response.ok ? 'up' : 'down'))
      .catch(() => {
        if (!request.signal.aborted) setServer('down')
      })
    return () => request.abort()
  }, [])

  return (
    <main>
      <h1>{text.appName}</h1>
      <p role="status">{text.server[server]}</p>
    </main>
  )
}
