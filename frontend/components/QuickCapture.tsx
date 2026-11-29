"use client";

import { AnimatePresence, motion } from "motion/react";
import Link from "next/link";
import { useState } from "react";
import { mutate as globalMutate } from "swr";
import { ApiError, post } from "@/lib/api";
import { MODALITY_LABEL, salary } from "@/lib/format";
import type { ApplicationDetail, JobDraft, Status } from "@/lib/types";
import { Confetti } from "./Confetti";
import { CompanyAvatar, ErrorNote, SourceTag } from "./ui";

type Result = { kind: "saved"; id: string; status: Status } | { kind: "duplicate"; id: string };

/**
 * Guardado en un toque: enseña lo que se ha leído de la oferta y dos botones grandes.
 * Lo usan "Nueva" (al pegar un enlace), "Compartir" del móvil y el botón del navegador.
 */
export function QuickCapture({ draft, onEdit }: { draft: JobDraft; onEdit: () => void }) {
  const [busy, setBusy] = useState<Status | null>(null);
  const [result, setResult] = useState<Result | null>(null);
  const [error, setError] = useState<string | null>(null);

  const complete = Boolean(draft.company && draft.position);
  const chips = [draft.location, draft.modality && MODALITY_LABEL[draft.modality], salary(draft.salaryMin, draft.salaryMax)].filter(
    Boolean,
  ) as string[];

  async function save(status: Status) {
    setBusy(status);
    setError(null);
    try {
      const created = await post<ApplicationDetail>("applications", {
        company: draft.company,
        position: draft.position,
        url: draft.url,
        source: draft.source,
        location: draft.location,
        modality: draft.modality,
        salaryMin: draft.salaryMin,
        salaryMax: draft.salaryMax,
        notes: draft.description,
        status,
      });
      setResult({ kind: "saved", id: created.id, status });
      globalMutate((k) => typeof k === "string" && (k.startsWith("applications") || k === "stats"));
    } catch (err) {
      if (err instanceof ApiError && err.status === 409 && typeof err.body.existingId === "string") {
        setResult({ kind: "duplicate", id: err.body.existingId });
      } else {
        setError(err instanceof ApiError ? err.message : "No se ha podido guardar");
      }
    } finally {
      setBusy(null);
    }
  }

  return (
    <div>
      {result?.kind === "saved" && <Confetti burst={1} />}
      <motion.div
        initial={{ opacity: 0, y: 16, scale: 0.97 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ type: "spring", stiffness: 280, damping: 24 }}
        className="card p-5 shadow-[var(--shadow-lg)] md:p-6"
      >
        <div className="flex items-center gap-4">
          <CompanyAvatar name={draft.company ?? "?"} size={56} />
          <div className="min-w-0 flex-1">
            <p className="font-display text-xl leading-tight font-bold">{draft.position ?? "Puesto sin leer"}</p>
            <p className="truncate text-text-2">{draft.company ?? "Empresa sin leer"}</p>
          </div>
        </div>
        {chips.length > 0 && (
          <div className="mt-4 flex flex-wrap gap-1.5">
            {chips.map((c) => (
              <span key={c} className="rounded-full bg-surface-2 px-3 py-1 text-sm font-semibold text-text-2">
                {c}
              </span>
            ))}
          </div>
        )}
        <p className="mt-4 text-sm text-muted">
          Leída de <SourceTag name={draft.source} className="text-text-2" />
        </p>

        <AnimatePresence mode="wait">
          {result ? (
            <motion.div key="done" initial={{ opacity: 0, scale: 0.9 }} animate={{ opacity: 1, scale: 1 }} className="mt-5 text-center">
              <p className="text-5xl">{result.kind === "saved" ? "✅" : "👀"}</p>
              <p className="font-display mt-2 text-2xl font-bold">
                {result.kind === "saved" ? "¡Guardada!" : "Ya la tenías guardada"}
              </p>
              <Link href={`/c/${result.id}`} className="btn btn-dark mt-4 w-full">
                Ver candidatura
              </Link>
            </motion.div>
          ) : complete ? (
            <motion.div key="actions" className="mt-5 grid gap-2.5">
              <motion.button
                whileTap={{ scale: 0.96 }}
                onClick={() => save("APPLIED")}
                disabled={busy !== null}
                className="btn btn-primary text-lg"
                style={{ minHeight: "3.75rem" }}
              >
                {busy === "APPLIED" ? "Guardando…" : "✅ Ya la he enviado"}
              </motion.button>
              <motion.button whileTap={{ scale: 0.96 }} onClick={() => save("SAVED")} disabled={busy !== null} className="btn btn-soft">
                {busy === "SAVED" ? "Guardando…" : "🔖 Guardar para luego"}
              </motion.button>
              <button onClick={onEdit} className="mt-1 text-sm font-bold text-text-2 underline-offset-4 hover:underline">
                Cambiar algo antes de guardar
              </button>
            </motion.div>
          ) : (
            <motion.div key="incomplete" className="mt-5">
              <p className="rounded-2xl bg-surface-2 px-4 py-3 font-semibold text-text-2">
                😕 No hemos podido leer todos los datos de esta página. Complétalos tú.
              </p>
              <button onClick={onEdit} className="btn btn-primary mt-3 w-full">
                Completar datos
              </button>
            </motion.div>
          )}
        </AnimatePresence>
        {error && <ErrorNote>{error}</ErrorNote>}
      </motion.div>
    </div>
  );
}
