import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'

const inputCls =
  'w-full bg-[#0d0d1a] border border-purple-900/40 text-white rounded-lg px-4 py-2.5 text-sm focus:outline-none focus:border-purple-500 focus:ring-1 focus:ring-purple-500/40 transition-colors placeholder-gray-700'

export default function Cadastro() {
  const initialVerifyEmail = new URLSearchParams(window.location.search).get('verificar') || ''

  const [step, setStep] = useState<'register' | 'verify'>(initialVerifyEmail ? 'verify' : 'register')
  const [nome, setNome] = useState('')
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState(initialVerifyEmail)
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [codigo, setCodigo] = useState('')

  const [loading, setLoading] = useState(false)
  const [resending, setResending] = useState(false)
  const [cooldown, setCooldown] = useState(0)
  const [error, setError] = useState<string | null>(null)
  const [info, setInfo] = useState<string | null>(
    initialVerifyEmail
      ? `Digite o código de 6 dígitos enviado para ${initialVerifyEmail} ou clique em Reenviar código.`
      : null
  )

  useEffect(() => {
    if (cooldown <= 0) return
    const timer = setInterval(() => setCooldown((c) => Math.max(0, c - 1)), 1000)
    return () => clearInterval(timer)
  }, [cooldown])

  const base = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '')

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setInfo(null)

    if (password.length < 6) {
      setError('A senha deve ter pelo menos 6 caracteres.')
      return
    }
    if (password !== confirmPassword) {
      setError('As senhas não coincidem.')
      return
    }

    setLoading(true)
    try {
      const res = await fetch(`${base}/api/auth/register`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          nome: nome.trim(),
          username: username.trim().toLowerCase(),
          email: email.trim().toLowerCase(),
          password,
        }),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok) {
        setStep('verify')
        setCooldown(60)
        setInfo(data.message || `Código de verificação enviado para ${email.trim().toLowerCase()}.`)
      } else {
        setError(data.error || 'Não foi possível concluir o cadastro.')
      }
    } catch {
      setError('Erro de conexão ao servidor.')
    } finally {
      setLoading(false)
    }
  }

  const handleVerify = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setLoading(true)

    try {
      const res = await fetch(`${base}/api/auth/verify-email`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          email: email.trim().toLowerCase(),
          codigo: codigo.trim(),
        }),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok && data.token) {
        localStorage.setItem('jwt_token', data.token)
        localStorage.removeItem('vehicle_id')
        localStorage.removeItem('cached_carro')
        window.location.href = '/select-vehicle'
      } else {
        setError(data.error || 'Código inválido ou expirado.')
      }
    } catch {
      setError('Erro de conexão ao servidor.')
    } finally {
      setLoading(false)
    }
  }

  const handleResend = async () => {
    if (cooldown > 0 || resending) return
    setError(null)
    setInfo(null)
    setResending(true)
    try {
      const res = await fetch(`${base}/api/auth/resend-code`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email.trim().toLowerCase() }),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok) {
        setCooldown(60)
        setInfo(data.message || 'Novo código enviado para seu e-mail.')
      } else {
        setError(data.error || 'Não foi possível reenviar o código.')
      }
    } catch {
      setError('Erro de conexão ao servidor.')
    } finally {
      setResending(false)
    }
  }

  return (
    <div className="min-h-screen bg-[#0a0a12] flex items-center justify-center px-4 py-8">
      <div className="absolute inset-0 overflow-hidden pointer-events-none">
        <div className="absolute top-1/3 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[600px] h-[600px] bg-purple-700/10 rounded-full blur-3xl" />
      </div>

      <div className="relative w-full max-w-md">
        <div className="text-center mb-7">
          <div className="inline-flex items-center justify-center w-24 h-16 rounded-2xl bg-purple-600/20 border border-purple-500/30 mb-4 px-3 shadow-lg shadow-purple-950/30">
            <span className="text-white font-extrabold text-2xl tracking-widest">
              DR<span className="text-purple-400">M</span>
            </span>
          </div>
          <h1 className="text-2xl font-bold text-white">
            {step === 'register' ? 'Criar sua conta' : 'Verifique seu e-mail'}
          </h1>
          <p className="text-gray-500 text-sm mt-1">
            {step === 'register'
              ? 'Gerencie carros e motos com alertas, custos e dossiê'
              : 'Confirme o código de 6 dígitos enviado pelo Gmail'}
          </p>
        </div>

        <div className="bg-[#13131f] border border-purple-900/40 rounded-2xl p-6 sm:p-8 shadow-xl shadow-purple-950/30">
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

          {step === 'register' ? (
            <form onSubmit={handleRegister} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">Nome</label>
                <input
                  type="text"
                  required
                  value={nome}
                  onChange={(e) => setNome(e.target.value)}
                  className={inputCls}
                  placeholder="Seu nome completo"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">Usuário</label>
                <input
                  type="text"
                  required
                  value={username}
                  onChange={(e) => setUsername(e.target.value.replace(/\s+/g, ''))}
                  className={inputCls}
                  placeholder="ex: joaosilva"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">E-mail</label>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className={inputCls}
                  placeholder="seuemail@gmail.com"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-gray-400 mb-1.5">Senha</label>
                  <input
                    type="password"
                    required
                    minLength={6}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className={inputCls}
                    placeholder="mín. 6 caracteres"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-gray-400 mb-1.5">Confirmar senha</label>
                  <input
                    type="password"
                    required
                    minLength={6}
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
                    className={inputCls}
                    placeholder="repita a senha"
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={loading}
                className="w-full mt-2 bg-gradient-to-r from-purple-600 to-purple-500 hover:from-purple-700 hover:to-purple-600 disabled:opacity-50 text-white py-2.5 rounded-lg font-semibold text-sm transition-all shadow-lg shadow-purple-900/40"
              >
                {loading ? 'Enviando código...' : 'Criar conta e enviar código'}
              </button>
            </form>
          ) : (
            <form onSubmit={handleVerify} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">E-mail</label>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className={inputCls}
                  placeholder="seuemail@gmail.com"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-gray-400 mb-1.5">
                  Código de verificação (6 dígitos)
                </label>
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  required
                  autoFocus
                  value={codigo}
                  onChange={(e) => setCodigo(e.target.value.replace(/\D/g, ''))}
                  className="w-full bg-[#0d0d1a] border border-purple-700/60 text-purple-300 rounded-xl px-4 py-3 text-center text-2xl font-bold tracking-[0.5em] focus:outline-none focus:border-purple-400 transition-colors"
                  placeholder="000000"
                />
              </div>

              <button
                type="submit"
                disabled={loading || codigo.length < 6}
                className="w-full bg-gradient-to-r from-purple-600 to-purple-500 hover:from-purple-700 hover:to-purple-600 disabled:opacity-50 text-white py-2.5 rounded-lg font-semibold text-sm transition-all shadow-lg shadow-purple-900/40"
              >
                {loading ? 'Verificando...' : 'Confirmar e Entrar'}
              </button>

              <div className="flex items-center justify-between pt-2 text-xs">
                <button
                  type="button"
                  onClick={() => {
                    setStep('register')
                    setError(null)
                    setInfo(null)
                  }}
                  className="text-gray-500 hover:text-gray-300 transition-colors"
                >
                  ← Alterar dados
                </button>
                <button
                  type="button"
                  onClick={handleResend}
                  disabled={cooldown > 0 || resending}
                  className="text-purple-400 hover:text-purple-300 disabled:text-gray-600 font-medium transition-colors"
                >
                  {resending
                    ? 'Reenviando...'
                    : cooldown > 0
                      ? `Reenviar em ${cooldown}s`
                      : 'Reenviar código'}
                </button>
              </div>
            </form>
          )}

          <div className="mt-6 pt-5 border-t border-purple-900/30 text-center">
            <p className="text-xs text-gray-500">
              Já tem conta?{' '}
              <Link to="/login" className="text-purple-400 hover:text-purple-300 font-semibold transition-colors">
                Fazer login
              </Link>
            </p>
          </div>
        </div>

        <p className="text-center text-gray-700 text-xs mt-6">
          DRM · {new Date().getFullYear()}
        </p>
      </div>
    </div>
  )
}
