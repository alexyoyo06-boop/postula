"use client";

import { AnimatePresence, motion } from "motion/react";
import { useEffect, useRef, useState } from "react";

/**
 * Código del botón de marcadores. Abre /compartir en una ventanita y le manda, por postMessage,
 * el JSON-LD, las etiquetas meta y el título de la página que estás viendo. Así se leen también
 * ofertas que solo se ven con tu sesión iniciada (LinkedIn), sin que Postula toque tus cookies.
 */
function bookmarkletCode(origin: string) {
  const js = `(()=>{const o=${JSON.stringify(origin)};const u=encodeURIComponent(location.href);const w=window.open(o+'/compartir?bm=1&url='+u,'postula','width=460,height=780');if(!w){location.href=o+'/compartir?url='+u;return}const q=s=>[...document.querySelectorAll(s)].map(e=>e.outerHTML).join('');const h='<html><head><title>'+document.title.replace(/</g,'')+'</title>'+q('meta[property^="og:"],meta[name="description"]')+q('script[type="application/ld+json"]')+'</head></html>';const f=e=>{if(e.origin===o&&e.data==='postula-ready'){w.postMessage({postulaHtml:h},o);removeEventListener('message',f)}};addEventListener('message',f)})()`;
  return `javascript:${encodeURIComponent(js)}`;
}

export function BookmarkletCard() {
  const link = useRef<HTMLAnchorElement>(null);
  const [open, setOpen] = useState(false);

  // React bloquea href="javascript:..." en JSX, así que lo ponemos directamente en el DOM
  useEffect(() => {
    link.current?.setAttribute("href", bookmarkletCode(window.location.origin));
  }, []);

  return (
    <motion.section initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="card p-5 md:p-6">
      <div className="flex items-start gap-4">
        <span className="grid size-12 shrink-0 place-items-center rounded-2xl bg-primary-soft text-2xl">⚡</span>
        <div className="min-w-0 flex-1">
          <h3 className="font-display text-xl font-bold">Botón «Guardar en Postula»</h3>
          <p className="mt-1 text-text-2">
            Para el ordenador. Estás viendo una oferta en cualquier web, lo pulsas y queda guardada. Funciona incluso en
            LinkedIn.
          </p>
        </div>
      </div>

      <div className="mt-5 flex flex-col items-center gap-2 rounded-[1.4rem] border-2 border-dashed border-line p-5 text-center">
        <motion.a
          ref={link}
          draggable
          onClick={(e) => {
            e.preventDefault();
            setOpen(true);
          }}
          animate={{ y: [0, -4, 0] }}
          transition={{ repeat: Infinity, duration: 2.2, ease: "easeInOut" }}
          className="btn btn-primary cursor-grab active:cursor-grabbing"
        >
          ⚡ Guardar en Postula
        </motion.a>
        <p className="text-sm font-semibold text-muted">Arrástralo a tu barra de marcadores ↑</p>
      </div>

      <button onClick={() => setOpen((o) => !o)} className="btn btn-soft btn-sm mt-4">
        {open ? "Ocultar pasos" : "¿Cómo se instala?"}
      </button>
      <AnimatePresence>
        {open && (
          <motion.ol
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: "auto" }}
            exit={{ opacity: 0, height: 0 }}
            className="mt-3 grid gap-2 overflow-hidden text-[0.95rem]"
          >
            {[
              "Si no ves la barra de marcadores, pulsa Ctrl + Mayús + B.",
              "Arrastra el botón naranja de arriba hasta esa barra y suéltalo.",
              "Abre una oferta en InfoJobs, LinkedIn o donde sea y pulsa «Guardar en Postula».",
              "Se abre una ventanita con la oferta: pulsa «Ya la he enviado» o «Guardar para luego».",
            ].map((step, i) => (
              <li key={i} className="flex gap-3 rounded-2xl bg-surface-2 px-4 py-3">
                <span className="grid size-7 shrink-0 place-items-center rounded-full bg-primary text-sm font-bold text-primary-ink">
                  {i + 1}
                </span>
                {step}
              </li>
            ))}
          </motion.ol>
        )}
      </AnimatePresence>
    </motion.section>
  );
}
