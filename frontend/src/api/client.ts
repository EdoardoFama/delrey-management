const base = (import.meta.env.VITE_API_URL || '').replace(/\/$/, '')

function getAuthHeader(): Record<string, string> {
  const token = localStorage.getItem('jwt_token')
  return token ? { Authorization: `Bearer ${token}` } : {}
}

function getVehicleHeader(): Record<string, string> {
  const vehicleId = localStorage.getItem('vehicle_id')
  return vehicleId ? { 'X-Vehicle-Id': vehicleId } : {}
}

async function extractErrorMessage(res: Response): Promise<string> {
  try {
    const data = await res.json() as { error?: string }
    if (data?.error) return data.error
  } catch {
    // ignore non-JSON body
  }
  return `Erro ${res.status}`
}

function handleUnauthorized(): never {
  localStorage.removeItem('jwt_token')
  localStorage.removeItem('cached_carro')
  window.location.href = '/login'
  throw new Error('Não autenticado')
}

async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const res = await fetch(base + path, {
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
      ...getAuthHeader(),
      ...getVehicleHeader(),
      ...options?.headers,
    },
    ...options,
  })

  if (res.status === 401) {
    handleUnauthorized()
  }

  if (!res.ok) throw new Error(await extractErrorMessage(res))
  if (res.status === 204) return undefined as T
  return res.json()
}

export const api = {
  getDashboard: (ano?: number, mes?: number | null) => {
    const params = new URLSearchParams()
    if (ano != null) params.set('ano', String(ano))
    if (mes != null) params.set('mes', String(mes))
    const qs = params.toString()
    return request(`/api/dashboard${qs ? `?${qs}` : ''}`)
  },
  getTrocas: (tipo?: string) => request(`/api/trocas${tipo ? `?tipo=${tipo}` : ''}`),
  createTroca: (body: unknown) => request('/api/trocas', { method: 'POST', body: JSON.stringify(body) }),
  deleteTroca: (id: number) => request(`/api/trocas/${id}`, { method: 'DELETE' }),
  getPecas: (q?: string) => request(`/api/pecas${q ? `?q=${encodeURIComponent(q)}` : ''}`),
  getPeca: (id: number) => request(`/api/pecas/${id}`),
  getCategorias: () => request('/api/pecas/categorias'),
  createPeca: (body: { nome: string; categoriaId: number }) =>
    request('/api/pecas', { method: 'POST', body: JSON.stringify(body) }),
  getCarro: () => request('/api/carro'),
  listCarros: () => request('/api/carro/list'),
  createCarro: (body: unknown) => request('/api/carro/new', { method: 'POST', body: JSON.stringify(body) }),
  updateCarro: (body: unknown) => request('/api/carro', { method: 'PUT', body: JSON.stringify(body) }),
  updatePeca: (id: number, body: unknown) => request(`/api/pecas/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  updateTroca: (id: number, body: unknown) => request(`/api/trocas/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  getProjecao: () => request('/api/projecao'),
  getHodometro: () => request('/api/hodometro'),
  createLeituraKm: (body: unknown) => request('/api/hodometro', { method: 'POST', body: JSON.stringify(body) }),
  updateLeituraKm: (id: number, body: unknown) => request(`/api/hodometro/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  deleteLeituraKm: (id: number) => request(`/api/hodometro/${id}`, { method: 'DELETE' }),
  getCombustivel: (ano?: number, mes?: number, posto?: string, tipo?: string) => {
    const params = new URLSearchParams()
    if (ano != null) params.set('ano', String(ano))
    if (mes != null) params.set('mes', String(mes))
    if (posto) params.set('posto', posto)
    if (tipo) params.set('tipo', tipo)
    const qs = params.toString()
    return request(`/api/combustivel${qs ? `?${qs}` : ''}`)
  },
  createAbastecimento: (body: unknown) => request('/api/combustivel', { method: 'POST', body: JSON.stringify(body) }),
  updateAbastecimento: (id: number, body: unknown) => request(`/api/combustivel/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  deleteAbastecimento: (id: number) => request(`/api/combustivel/${id}`, { method: 'DELETE' }),
  getProblemas: (status?: string) => request(`/api/problemas${status ? `?status=${status}` : ''}`),
  createProblema: (body: unknown) => request('/api/problemas', { method: 'POST', body: JSON.stringify(body) }),
  updateProblema: (id: number, body: unknown) => request(`/api/problemas/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  deleteProblema: (id: number) => request(`/api/problemas/${id}`, { method: 'DELETE' }),
  getAlertasManutencao: () => request('/api/alertas/manutencao'),
  getGarantia: () => request('/api/alertas/garantia'),
  getAnexos: (trocaId: number) => request(`/api/anexos?trocaId=${trocaId}`),
  deleteAnexo: (id: number) => request(`/api/anexos/${id}`, { method: 'DELETE' }),
  uploadAnexo: async (trocaId: number, file: File, descricao?: string) => {
    const form = new FormData()
    form.append('file', file)
    form.append('trocaId', String(trocaId))
    if (descricao) form.append('descricao', descricao)
    const res = await fetch(`${base}/api/anexos`, {
      method: 'POST',
      credentials: 'include',
      headers: { ...getAuthHeader(), ...getVehicleHeader() },
      body: form
    })
    if (res.status === 401) handleUnauthorized()
    if (!res.ok) throw new Error(await extractErrorMessage(res))
    return res.json()
  },
  uploadCarroFoto: async (file: File) => {
    const form = new FormData()
    form.append('file', file)
    const res = await fetch(`${base}/api/carro/foto`, {
      method: 'POST',
      credentials: 'include',
      headers: { ...getAuthHeader(), ...getVehicleHeader() },
      body: form
    })
    if (res.status === 401) handleUnauthorized()
    if (!res.ok) throw new Error(await extractErrorMessage(res))
    return res.json()
  },
}
