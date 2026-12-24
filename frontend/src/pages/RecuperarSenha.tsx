import { useState } from 'react'
import { Link } from 'react-router-dom'

const inputCls =
  'w-full bg-[#0d0d1a] border border-purple-900/40 text-white rounded-lg px-4 py-2.5 text-sm focus:outline-none focus:border-purple-500 focus:ring-1 focus:ring-purple-500/40 transition-colors placeholder-gray-700'

export default function RecuperarSenha() {
  const [step, setStep] = useState<'request' | 'reset'>('request')
  const [email, setEmail] = useState('')
  const [codigo, setCodigo] = useState('')
  const [novaSenha, setNovaSenha] = useState('')
  const [confirmSenha, setConfirmSenha] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [info, setInfo] = useState<string | null>(null)

  const base = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '')

  const handleRequest = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setInfo(null)
    setLoading(true)
    try {
      const res = await fetch(`${base}/api/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email.trim().toLowerCase() }),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok) {
        setStep('reset')
        setInfo(data.message || 'Código enviado para seu e-mail.')
      } else {
        setError(data.error || 'Erro ao solicitar recuperação.')
      }
    } catch {
      setError('Erro de conexão ao servidor.')
    } finally {
      setLoading(false)
    }
  }

  const handleReset = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    if (novaSenha.length < 6) {
      setError('A nova senha deve ter pelo menos 6 caracteres.')
      return
    }
    if (novaSenha !== confirmSenha) {
      setError('As senhas não coincidem.')
      return
    }
    setLoading(true)
    try {
      const res = await fetch(`${base}/api/auth/reset-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          email: email.trim().toLowerCase(),
          codigo: codigo.trim(),
          novaSenha,
        }),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok) {
        window.location.href = '/login?reset=ok'
      } else {
        setError(data.error || 'Não foi possível redefinir a senha.')
      }
    } catch {
      setError('Erro de conexão ao servidor.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen bg-[#0a0a12] flex items-center justify-center px-4 py-8">
      <div className="absolute inset-0 overflow-hidden pointer-events-none">
        <div className="absolute top-1/3 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[600px] h-[600px] bg-purple-700/10 rounded-full blur-3xl" />
      </div>

      <div className="relative w-full max-w-sm">
        <div className="text-center mb-7">
          <div className="inline-flex items-center justify-center w-24 h-16 rounded-2xl bg-purple-600/20 border border-purple-500/30 mb-4 px-3 shadow-lg shadow-purple-950/30">
            <span className="text-white font-extrabold text-2xl tracking-widest">
              DR<span className="text-purple-400">M</span>
            </span>
          </div>
          <h1 className="text-2xl font-bold text-white">Recuperar senha</h1>
          <p className="text-gray-500 text-sm mt-1">
            {step === 'request'
              ? 'Informe seu e-mail cadastrado para receber o código'
              : 'Digite o código recebido e escolha uma nova senha'}
          </p>
        </div>

        <div className="bg-[#13131f] border border-purple-900/40 rounded-2xl p-7 shadow-xl shadow-purple-950/30">
          {error && (
            <div className="mb-4 px-4 py-3 rounded-lg bg-red-500/10 border border-red-500/30 text-red-400 text-sm">
              {error}
            </div>
          )}
          {info && !error && (
            <div className="mb-4 px-4 py-3 rounded-lg bg-purple-500/10 border border-purple-500/30 text-purple-300 text-sm">
              {info}
            </div>
          )}

          {step === 'request' ? (
            <form onSubmit={handleRequest} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">E-mail cadastrado</label>
                <input
                  type="email"
                  required
                  autoFocus
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className={inputCls}
                  placeholder="seuemail@gmail.com"
                />
              </div>
              <button
                type="submit"
                disabled={loading}
                className="w-full bg-gradient-to-r from-purple-600 to-purple-500 hover:from-purple-700 hover:to-purple-600 disabled:opacity-50 text-white py-2.5 rounded-lg font-semibold text-sm transition-all shadow-lg shadow-purple-900/40"
              >
                {loading ? 'Enviando...' : 'Enviar código de recuperação'}
              </button>
            </form>
          ) : (
            <form onSubmit={handleReset} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">Código de 6 dígitos</label>
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  required
                  autoFocus
                  value={codigo}
                  onChange={(e) => setCodigo(e.target.value.replace(/\D/g, ''))}
                  className="w-full bg-[#0d0d1a] border border-purple-700/60 text-purple-300 rounded-xl px-4 py-2.5 text-center text-xl font-bold tracking-[0.45em] focus:outline-none focus:border-purple-400 transition-colors"
                  placeholder="000000"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">Nova senha</label>
                <input
                  type="password"
                  required
                  minLength={6}
                  value={novaSenha}
                  onChange={(e) => setNovaSenha(e.target.value)}
                  className={inputCls}
                  placeholder="mín. 6 caracteres"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">Confirmar nova senha</label>
                <input
                  type="password"
                  required
                  minLength={6}
                  value={confirmSenha}
                  onChange={(e) => setConfirmSenha(e.target.value)}
                  className={inputCls}
                  placeholder="repita a nova senha"
                />
              </div>
              <button
                type="submit"
                disabled={loading}
                className="w-full bg-gradient-to-r from-purple-600 to-purple-500 hover:from-purple-700 hover:to-purple-600 disabled:opacity-50 text-white py-2.5 rounded-lg font-semibold text-sm transition-all shadow-lg shadow-purple-900/40"
              >
                {loading ? 'Salvando...' : 'Redefinir senha'}
              </button>
            </form>
          )}

          <div className="mt-6 pt-5 border-t border-purple-900/30 text-center">
            <Link to="/login" className="text-xs text-purple-400 hover:text-purple-300 font-medium transition-colors">
              ← Voltar para o login
            </Link>
          </div>
        </div>
      </div>
    </div>
  )
}
