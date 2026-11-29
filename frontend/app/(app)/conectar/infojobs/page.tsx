"use client";

import { motion } from "motion/react";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { mutate as globalMutate } from "swr";
import { Confetti } from "@/components/Confetti";
import { post } from "@/lib/api";

type State = { kind: "loading" } | { kind: "ok"; created: number; updated: number } | { kind: "error"; message: string };

/** InfoJobs vuelve aquí con ?code=...&state=... tras autorizar. */
export default function InfoJobsCallback() {
  const [state, setState] = useState<State>({ kind: "loading" });
  const started = useRef(false);

  useEffect(() => {
    if (started.current) return; // en desarrollo React monta dos veces: el código solo vale una
    started.current = true;
    const params = new URLSearchParams(window.location.search);
    const code = params.get("code");
    const st = params.get("state");
    const request =
      code && st
        ? post<{ created: number; updated: number }>("integrations/infojobs/connect", { code, state: st })
        : Promise.reject(new Error(params.get("error_description") ?? "InfoJobs no ha devuelto la autorización."));
    request
      .then((r) => {
        setState({ kind: "ok", created: r.created, updated: r.updated });
        globalMutate((k) => typeof k === "string" && (k.startsWith("applications") || k.startsWith("integrations")));
      })
      .catch((err) => setState({ kind: "error", message: err instanceof Error ? err.message : "Algo ha fallado" }));
  }, []);

  return (
    <div className="mx-auto grid min-h-[70dvh] max-w-md place-items-center text-center">
      {state.kind === "ok" && <Confetti burst={1} />}
      <motion.div initial={{ opacity: 0, scale: 0.9 }} animate={{ opacity: 1, scale: 1 }} className="card w-full p-8">
        {state.kind === "loading" && (
          <>
            <motion.div className="text-6xl" animate={{ rotate: 360 }} transition={{ repeat: Infinity, duration: 1.2, ease: "linear" }}>
              🔄
            </motion.div>
            <p className="font-display mt-4 text-2xl font-bold">Trayendo tus candidaturas de InfoJobs…</p>
          </>
        )}
        {state.kind === "ok" && (
          <>
            <div className="text-6xl">🎉</div>
            <p className="font-display mt-4 text-2xl font-bold">¡InfoJobs conectado!</p>
            <p className="mt-2 text-text-2">
              {state.created} candidaturas nuevas{state.updated ? ` y ${state.updated} actualizadas` : ""}.
            </p>
            <Link href="/" className="btn btn-primary mt-6 w-full">
              Ver mis candidaturas
            </Link>
          </>
        )}
        {state.kind === "error" && (
          <>
            <div className="text-6xl">😕</div>
            <p className="font-display mt-4 text-2xl font-bold">No se ha podido conectar</p>
            <p className="mt-2 text-text-2">{state.message}</p>
            <Link href="/ajustes" className="btn btn-soft mt-6 w-full">
              Volver a Ajustes
            </Link>
          </>
        )}
      </motion.div>
    </div>
  );
}
