import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './main.scss'
import App from './App.tsx'
import { aplicarTema, obterTema } from './comum/utils/tema'

// Garante o data-theme no <html> antes do primeiro render (o script inline do
// index.html ja aplica o mais cedo possivel; isto e a rede de seguranca).
aplicarTema(obterTema())

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
