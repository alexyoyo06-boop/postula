"use client";

import { AnimatePresence, motion } from "motion/react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ApplicationForm } from "@/components/ApplicationForm";
import { IconLink } from "@/components/icons";
import { QuickCapture } from "@/components/QuickCapture";
import { ErrorNote, PageTitle } from "@/components/ui";
import { ApiError, post } from "@/lib/api";
import { clearDraft, draftToInput, useStashedDraft } from "@/lib/draft";
import type { ApplicationDetail, ApplicationInput, JobDraft } from "@/lib/types";

const looksLikeUrl = (s: string) => /^https?:\/\/\S+$/i.test(s.trim());

export default function NewApplicationPage() {
  const router = useRouter();
  const stashed = useStashedDraft(); // viene de "Cambiar algo antes de guardar" o del buscador
  const [read, setRead] = useState<JobDraft | null>(null);
  const [editing, setEditing] = useState(false);
  const [manual, setManual] = useState(false);
  const [link, setLink] = useState("");
  const [reading, setReading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const formDraft = read ?? stashed;
  const showForm = manual || editing || (stashed !== null && read === null);

  async function readLink(url: string) {
    if (!looksLikeUrl(url)) return;
    setReading(true);
    setError(null);
    setEditing(false);
    try {
      const d = await post<JobDraft>("jobs/import-url", { url: url.trim() });
      setRead({ ...d, url: d.url ?? url.trim() });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "No se ha podido leer el enlace");
    } finally {
      setReading(false);
    }
  }

  async function save(input: ApplicationInput) {
    try {
      const created = await post<ApplicationDetail>("applications", input);
      clearDraft();
      router.push(`/c/${created.id}`);
    } catch (err) {
      if (err instanceof ApiError && err.status === 409 && typeof err.body.existingId === "string") {
        clearDraft();
        router.push(`/c/${err.body.existingId}`);
        return;
      }
      throw err;
    }
  }

  return (
    <div className="mx-auto max-w-2xl">
      <PageTitle subtitle="Pega el enlace de la oferta y la guardas en un toque.">Nueva candidatura</PageTitle>

      {/* ---------- pegar enlace ---------- */}
      <motion.section
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ delay: 0.08 }}
        className="rounded-2xl border-2 border-text p-5 md:p-6"
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            readLink(link);
          }}
          className="flex flex-col gap-2.5 sm:flex-row"
        >
          <label className="relative flex-1">
            <IconLink className="absolute top-1/2 left-4 -translate-y-1/2 text-primary" width={20} height={20} strokeWidth={2.2} />
            <input
              value={link}
              onChange={(e) => setLink(e.target.value)}
              onPaste={(e) => {
                // al pegar, se lee sin tener que pulsar nada
                const pasted = e.clipboardData.getData("text");
                if (looksLikeUrl(pasted)) {
                  e.preventDefault();
                  setLink(pasted.trim());
                  readLink(pasted);
                }
              }}
              type="url"
              inputMode="url"
              enterKeyHint="go"
              placeholder="Pega aquí el enlace de la oferta"
              className="field rounded-full pl-12"
            />
          </label>
          <motion.button whileTap={{ scale: 0.95 }} className="btn btn-primary shrink-0" disabled={reading || !looksLikeUrl(link)}>
            {reading ? "Leyendo…" : "Leer oferta"}
          </motion.button>
        </form>
        <p className="mt-2.5 px-2 text-sm text-text-2">InfoJobs, LinkedIn, Indeed, Tecnoempleo o la web de la empresa.</p>
        {error && <ErrorNote>{error}</ErrorNote>}
      </motion.section>

      <AnimatePresence mode="wait">
        {reading && (
          <motion.div key="reading" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} className="mt-6 grid place-items-center rounded-2xl bg-surface-2 p-10">
            <div className="flex gap-1.5" aria-hidden>
              {[0, 1, 2, 3].map((i) => (
                <motion.span
                  key={i}
                  className="h-2 w-10 rounded-full bg-primary"
                  animate={{ opacity: [0.2, 1, 0.2] }}
                  transition={{ repeat: Infinity, duration: 1.2, delay: i * 0.15 }}
                />
              ))}
            </div>
            <p className="mt-3 font-bold">Leyendo la oferta…</p>
          </motion.div>
        )}
        {!reading && read && !editing && (
          <motion.div key="capture" className="mt-6">
            <QuickCapture draft={read} onEdit={() => setEditing(true)} />
          </motion.div>
        )}
      </AnimatePresence>

      {showForm ? (
        <motion.div initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="mt-8">
          <ApplicationForm
            key={formDraft ? `d-${formDraft.url ?? formDraft.position}` : "empty"}
            initial={formDraft ? draftToInput(formDraft) : {}}
            askInitialStatus
            submitLabel="Guardar candidatura"
            onSubmit={save}
          />
        </motion.div>
      ) : (
        !read &&
        !reading && (
          <div className="mt-8 text-center">
            <button onClick={() => setManual(true)} className="btn btn-soft">
              No tengo enlace, la escribo a mano
            </button>
          </div>
        )
      )}
    </div>
  );
}
