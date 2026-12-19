interface InstallAppModalProps {
  isIos: boolean
  onClose: () => void
}

export default function InstallAppModal({ isIos, onClose }: InstallAppModalProps) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/75 backdrop-blur-sm animate-fadeIn"
      onClick={onClose}
    >
      <div
        className="bg-[#131322] border border-purple-900/50 rounded-2xl p-6 w-full max-w-md shadow-2xl shadow-purple-950/50"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-3 border-b border-purple-900/30 pb-4">
          <div className="flex items-center gap-3">
            <img
              src="/icons/icon-192.png"
              alt="Del Rey Management"
              className="w-12 h-12 rounded-xl border border-purple-500/30 shadow-md"
            />
            <div>
              <h2 className="text-base font-bold text-white">Instalar no Celular</h2>
              <p className="text-xs text-purple-300/80">Del Rey Management · App</p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="text-gray-500 hover:text-white p-1 rounded-lg transition-colors"
            aria-label="Fechar"
          >
            ✕
          </button>
        </div>

        <div className="mt-4 space-y-4 text-sm text-gray-300">
          {isIos ? (
            <>
              <p className="text-xs text-gray-400">
                No iPhone / iPad (Safari), a instalação é feita pelo menu do navegador em 3 passos rápidos:
              </p>
              <ol className="space-y-3 text-xs">
                <li className="flex items-start gap-3 p-3 rounded-xl bg-[#0c0c17] border border-purple-900/30">
                  <span className="w-6 h-6 rounded-full bg-purple-600/30 border border-purple-500/40 text-purple-200 font-bold flex items-center justify-center shrink-0">
                    1
                  </span>
                  <span>
                    Toque no botão <strong className="text-white">Compartilhar</strong> (ícone de quadrado com seta para cima <strong className="text-purple-300">⬆️</strong>) na barra inferior do Safari.
                  </span>
                </li>
                <li className="flex items-start gap-3 p-3 rounded-xl bg-[#0c0c17] border border-purple-900/30">
                  <span className="w-6 h-6 rounded-full bg-purple-600/30 border border-purple-500/40 text-purple-200 font-bold flex items-center justify-center shrink-0">
                    2
                  </span>
                  <span>
                    Role a lista para baixo e toque em <strong className="text-white">Adicionar à Tela de Início</strong>.
                  </span>
                </li>
                <li className="flex items-start gap-3 p-3 rounded-xl bg-[#0c0c17] border border-purple-900/30">
                  <span className="w-6 h-6 rounded-full bg-purple-600/30 border border-purple-500/40 text-purple-200 font-bold flex items-center justify-center shrink-0">
                    3
                  </span>
                  <span>
                    Toque em <strong className="text-white">Adicionar</strong> no canto superior direito. O app aparecerá na sua tela inicial!
                  </span>
                </li>
              </ol>
            </>
          ) : (
            <>
              <p className="text-xs text-gray-400">
                Para instalar como aplicativo no Android ou computador (Chrome / Edge):
              </p>
              <ol className="space-y-3 text-xs">
                <li className="flex items-start gap-3 p-3 rounded-xl bg-[#0c0c17] border border-purple-900/30">
                  <span className="w-6 h-6 rounded-full bg-purple-600/30 border border-purple-500/40 text-purple-200 font-bold flex items-center justify-center shrink-0">
                    1
                  </span>
                  <span>
                    Toque no menu do navegador (<strong className="text-white">⋮</strong> no canto superior direito do Chrome).
                  </span>
                </li>
                <li className="flex items-start gap-3 p-3 rounded-xl bg-[#0c0c17] border border-purple-900/30">
                  <span className="w-6 h-6 rounded-full bg-purple-600/30 border border-purple-500/40 text-purple-200 font-bold flex items-center justify-center shrink-0">
                    2
                  </span>
                  <span>
                    Escolha <strong className="text-white">Instalar aplicativo</strong> ou <strong className="text-white">Adicionar à tela inicial</strong>.
                  </span>
                </li>
                <li className="flex items-start gap-3 p-3 rounded-xl bg-[#0c0c17] border border-purple-900/30">
                  <span className="w-6 h-6 rounded-full bg-purple-600/30 border border-purple-500/40 text-purple-200 font-bold flex items-center justify-center shrink-0">
                    3
                  </span>
                  <span>
                    Confirme em <strong className="text-white">Instalar</strong>. Ele abrirá em tela cheia como um app nativo!
                  </span>
                </li>
              </ol>
            </>
          )}
        </div>

        <div className="mt-5 flex justify-end">
          <button
            onClick={onClose}
            className="px-5 py-2 rounded-xl text-xs font-semibold bg-purple-600 hover:bg-purple-700 text-white transition-colors"
          >
            Entendi
          </button>
        </div>
      </div>
    </div>
  )
}
