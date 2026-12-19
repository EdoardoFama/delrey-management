import { useState, useRef, useEffect } from 'react'

interface SuggestionInputProps {
  type?: 'text' | 'number'
  step?: string
  required?: boolean
  value: string
  onChange: (value: string) => void
  suggestions: string[]
  placeholder?: string
  className?: string
  suffix?: string
}

export default function SuggestionInput({
  type = 'text',
  step,
  required,
  value,
  onChange,
  suggestions,
  placeholder,
  className = '',
  suffix,
}: SuggestionInputProps) {
  const [open, setOpen] = useState(false)
  const containerRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    function handleOutside(e: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false)
      }
    }
    document.addEventListener('mousedown', handleOutside)
    return () => document.removeEventListener('mousedown', handleOutside)
  }, [])

  const trimmed = value.trim().toLowerCase()
  const filtered = suggestions
    .filter((s) => {
      if (!s) return false
      if (!trimmed) return true
      return s.toLowerCase().includes(trimmed) && s.toLowerCase() !== trimmed
    })
    .slice(0, 8)

  return (
    <div ref={containerRef} className="relative">
      <input
        type={type}
        step={step}
        required={required}
        value={value}
        onFocus={() => setOpen(true)}
        onChange={(e) => {
          onChange(e.target.value)
          setOpen(true)
        }}
        placeholder={placeholder}
        autoComplete="off"
        className={className}
      />

      {open && filtered.length > 0 && (
        <ul className="absolute left-0 right-0 top-full mt-1 z-30 max-h-48 overflow-y-auto rounded-xl bg-[#131322] border border-purple-700/50 shadow-xl shadow-black/60 py-1 animate-fadeIn">
          <li className="px-3 py-1 text-[10px] font-semibold uppercase tracking-wider text-purple-300/60 select-none">
            Salvos anteriormente
          </li>
          {filtered.map((item) => (
            <li key={item}>
              <button
                type="button"
                onMouseDown={(e) => {
                  e.preventDefault()
                  onChange(item)
                  setOpen(false)
                }}
                className="w-full text-left px-3 py-2 text-sm text-gray-200 hover:bg-purple-600/25 hover:text-white transition-colors flex items-center justify-between gap-2"
              >
                <span className="truncate">{item}</span>
                {suffix && <span className="text-xs text-purple-400/70 shrink-0">{suffix}</span>}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
