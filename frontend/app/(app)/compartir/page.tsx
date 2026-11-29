"use client";

import { motion } from "motion/react";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { QuickCapture } from "@/components/QuickCapture";
import { Empty } from "@/components/ui";
import { ApiError, post } from "@/lib/api";
import { stashDraft } from "@/lib/draft";
import type { JobDraft } from "@/lib/types";

type State = { kind: "loading" } | { kind: "ready"; draft: JobDraft } | { kind: "error"; message: string };

/** Busca el primer enlace http(s) en un texto ("Mira esta oferta: https://..."). */
function firstUrl(...texts: (string | null)[]): string | null {
  for (const t of texts) {
    const m = t?.match(/https?:\/\/[^\s"'<>]+/);
    if (m) return m[0];
  }
  return null;
}

/**
 * Entrada rápida. Llega de:
 *  - "Compartir → Postula" en el móvil (share_target del manifest): ?url=&text=&title=
 *  - el botón del navegador: ?bm=1&url=...  → además recibe por postMessage el HTML de la oferta
 *    tal y como lo ve el usuario (con su sesión), así funciona también en LinkedIn.
 */
export default function SharePage() {
  const router = useRouter();
  const [state, setState] = useState<State>({ kind: "loading" });
  const started = useRef(false);

  useEffect(() => {
    if (started.current) return;
    started.current = true;

    const params = new URLSearchParams(window.location.search);
    const url = firstUrl(params.get("url"), params.get("text"), params.get("title"));
    if (!url) {
      Promise.resolve().then(() =>
        setState({ kind: "error", message: "No hemos encontrado ningún enlace en lo que has compartido." }),
      );
      return;
    }

    const fromServer = () => post<JobDraft>("jobs/import-url", { url });
    const fromPage = (html: string) => post<JobDraft>("jobs/parse-html", { url, html });

    const bookmarklet = params.get("bm") === "1" && window.opener;
    const read: Promise<JobDraft> = bookmarklet
      ? new Promise<string | null>((resolve) => {
          const onMessage = (e: MessageEvent) => {
            if (e.source !== window.opener || typeof e.data?.postulaHtml !== "string") return;
            window.removeEventListener("message", onMessage);
            resolve(e.data.postulaHtml);
          };
          window.addEventListener("message", onMessage);
          window.opener.postMessage("postula-ready", "*");
          setTimeout(() => resolve(null), 2500); // si la página no responde, lo leemos desde el servidor
        }).then((html) => (html ? fromPage(html) : fromServer()))
      : fromServer();

    read
      .then((draft) => setState({ kind: "ready", draft: { ...draft, url: draft.url ?? url } }))
      .catch((err) => setState({ kind: "error", message: err instanceof ApiError ? err.message : "No se ha podido leer la oferta" }));
  }, []);

  function edit(draft: JobDraft) {
    stashDraft(draft);
    router.push("/nueva");
  }

  return (
    <div className="mx-auto max-w-md pt-8">
      <h1 className="font-display text-3xl font-extrabold">Guardar oferta</h1>
      <div className="mt-5">
        {state.kind === "loading" && (
          <div className="card grid place-items-center p-10 text-center">
            <motion.div className="text-5xl" animate={{ rotate: [0, 15, -15, 0] }} transition={{ repeat: Infinity, duration: 1 }}>
              🔎
            </motion.div>
            <p className="mt-3 font-bold">Leyendo la oferta…</p>
          </div>
        )}
        {state.kind === "ready" && <QuickCapture draft={state.draft} onEdit={() => edit(state.draft)} />}
        {state.kind === "error" && (
          <Empty emoji="😕" title="No se ha podido leer">
            <p>{state.message}</p>
            <button onClick={() => router.push("/nueva")} className="btn btn-primary mt-5">
              Añadirla a mano
            </button>
          </Empty>
        )}
      </div>
    </div>
  );
}
