import { useEffect, useState, useCallback } from 'react'

export interface BeforeInstallPromptEvent extends Event {
  readonly platforms: string[]
  readonly userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>
  prompt(): Promise<void>
}

// Guarda o evento globalmente caso dispare antes de algum componente montar
let deferredPromptGlobal: BeforeInstallPromptEvent | null = null
const listeners = new Set<() => void>()

function notifyListeners() {
  listeners.forEach((fn) => fn())
}

if (typeof window !== 'undefined') {
  window.addEventListener('beforeinstallprompt', (e: Event) => {
    e.preventDefault()
    deferredPromptGlobal = e as BeforeInstallPromptEvent
    notifyListeners()
  })

  window.addEventListener('appinstalled', () => {
    deferredPromptGlobal = null
    notifyListeners()
  })
}

function checkIsInstalled(): boolean {
  if (typeof window === 'undefined') return false
  const standaloneMedia = window.matchMedia?.('(display-mode: standalone)').matches
  const iosStandalone = (window.navigator as Navigator & { standalone?: boolean }).standalone === true
  return Boolean(standaloneMedia || iosStandalone)
}

function checkIsIos(): boolean {
  if (typeof window === 'undefined') return false
  const ua = window.navigator.userAgent || ''
  return /iphone|ipad|ipod/i.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)
}

export function usePwaInstall() {
  const [, setTick] = useState(0)
  const [isInstalled, setIsInstalled] = useState<boolean>(checkIsInstalled)
  const isIos = checkIsIos()

  useEffect(() => {
    const onUpdate = () => {
      setIsInstalled(checkIsInstalled())
      setTick((t) => t + 1)
    }
    listeners.add(onUpdate)

    const mq = window.matchMedia?.('(display-mode: standalone)')
    const onMediaChange = () => setIsInstalled(checkIsInstalled())
    mq?.addEventListener?.('change', onMediaChange)

    const onAppInstalled = () => setIsInstalled(true)
    window.addEventListener('appinstalled', onAppInstalled)

    return () => {
      listeners.delete(onUpdate)
      mq?.removeEventListener?.('change', onMediaChange)
      window.removeEventListener('appinstalled', onAppInstalled)
    }
  }, [])

  const promptInstall = useCallback(async (): Promise<'accepted' | 'dismissed' | 'manual'> => {
    if (!deferredPromptGlobal) {
      return 'manual'
    }
    try {
      await deferredPromptGlobal.prompt()
      const choice = await deferredPromptGlobal.userChoice
      if (choice.outcome === 'accepted') {
        deferredPromptGlobal = null
        notifyListeners()
      }
      return choice.outcome
    } catch {
      return 'manual'
    }
  }, [])

  return {
    isInstalled,
    isIos,
    hasNativePrompt: Boolean(deferredPromptGlobal),
    promptInstall,
  }
}
