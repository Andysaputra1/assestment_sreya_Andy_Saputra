import { useEffect, useRef, useState } from 'react'
import { Icon } from './Controls'

export type AddKind = 'asset' | 'category'

export default function AddMenu({ onSelect }: { onSelect: (kind: AddKind) => void }) {
  const [open, setOpen] = useState(false)
  const container = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    if (!open) return
    function closeOutside(event: PointerEvent) {
      if (event.target instanceof Node && !container.current?.contains(event.target)) setOpen(false)
    }
    document.addEventListener('pointerdown', closeOutside)
    return () => document.removeEventListener('pointerdown', closeOutside)
  }, [open])

  function close() {
    setOpen(false)
    trigger.current?.focus()
  }

  function choose(kind: AddKind) {
    close()
    onSelect(kind)
  }

  return (
    <div className="add-menu" ref={container}
      onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false) }}
      onKeyDown={event => { if (event.key === 'Escape') close() }}>
      <button className="add-trigger" ref={trigger} aria-expanded={open} aria-controls="add-options"
        onClick={() => setOpen(!open)}>
        <Icon name="plus" />Tambah<Icon name="down" />
      </button>
      <div id="add-options" role="group" aria-label="Pilihan tambah" hidden={!open}>
        <button onClick={() => choose('asset')}><Icon name="assets" />Tambah aset</button>
        <button onClick={() => choose('category')}><Icon name="folder" />Tambah kategori</button>
      </div>
    </div>
  )
}
