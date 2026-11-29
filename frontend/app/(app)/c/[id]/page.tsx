"use client";

import { AnimatePresence, motion } from "motion/react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import useSWR, { mutate as globalMutate } from "swr";
import { ApplicationForm } from "@/components/ApplicationForm";
import { Confetti } from "@/components/Confetti";
import { IconBack, IconCalendar, IconLink } from "@/components/icons";
import { CompanyAvatar, Empty, ErrorNote, SectionTitle, SourceTag, Steps } from "@/components/ui";
import { ApiError, del, fetcher, post, put } from "@/lib/api";
import { MODALITY_LABEL, STATUS_ACTION, STATUS_LABEL, salary, shortDate } from "@/lib/format";
import type { ApplicationDetail, ApplicationInput, Status } from "@/lib/types";

/** Enlace "Añadir a Google Calendar" para el día del aviso (evento de día completo). */
function googleCalendarUrl(a: ApplicationDetail): string | null {
  if (!a.followUpAt) return null;
  const [y, m, d] = a.followUpAt.split("-").map(Number);
  const next = new Date(y, m - 1, d + 1);
  const pad = (n: number) => String(n).padStart(2, "0");
  const end = `${next.getFullYear()}${pad(next.getMonth() + 1)}${pad(next.getDate())}`;
  const params = new URLSearchParams({
    action: "TEMPLATE",
    text: `Escribir a ${a.company} (${a.position})`,
    dates: `${a.followUpAt.replaceAll("-", "")}/${end}`,
    details: `Preguntar cómo va el proceso.${a.url ? `\n${a.url}` : ""}`,
  });
  return `https://calendar.google.com/calendar/render?${params}`;
}

export default function DetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const { data: a, error, isLoading, mutate } = useSWR<ApplicationDetail>(`applications/${id}`, fetcher);
  const [editing, setEditing] = useState(false);
  const [note, setNote] = useState("");
  const [moving, setMoving] = useState<Status | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [burst, setBurst] = useState(0);

  if (isLoading) return <div className="band mx-[calc(50%-50vw)] h-72 animate-pulse" />;
  if (error || !a)
    return (
      <Empty title="No encontramos esta candidatura">
        <p>Puede que se haya borrado.</p>
        <Link href="/" className="btn btn-soft mt-5">
          Volver al inicio
        </Link>
      </Empty>
    );

  const refreshLists = () => globalMutate((k) => typeof k === "string" && (k.startsWith("applications?") || k === "stats"));

  async function move(to: Status) {
    setMoving(to);
    setActionError(null);
    try {
      const updated = await post<ApplicationDetail>(`applications/${id}/status`, { status: to, note: note || null });
      await mutate(updated, { revalidate: false });
      setNote("");
      if (to === "OFFER" || to === "ACCEPTED") setBurst((b) => b + 1);
      refreshLists();
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : "No se ha podido cambiar el estado");
    } finally {
      setMoving(null);
    }
  }

  async function save(input: ApplicationInput) {
    const updated = await put<ApplicationDetail>(`applications/${id}`, input);
    await mutate(updated, { revalidate: false });
    setEditing(false);
    refreshLists();
  }

  async function remove() {
    if (!confirm(`¿Borrar la candidatura de ${a!.company}? No se puede deshacer.`)) return;
    await del(`applications/${id}`);
    refreshLists();
    router.push("/");
  }

  const cal = googleCalendarUrl(a);
  const facts: [string, React.ReactNode][] = [
    ["Ciudad", a.location ?? "—"],
    ["Modalidad", a.modality ? MODALITY_LABEL[a.modality] : "—"],
    ["Sueldo", salary(a.salaryMin, a.salaryMax) ?? "—"],
    ["Enviada", shortDate(a.appliedAt)],
    ["Aviso", a.followUpAt ? shortDate(a.followUpAt) : "—"],
    ["Portal", <SourceTag key="s" name={a.source} />],
  ];

  return (
    <article>
      <Confetti burst={burst} />

      {/* ---------- banda negra: empresa, puesto y fase ---------- */}
      <motion.header
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        className="band mx-[calc(50%-50vw)] px-4 pt-6 pb-10 md:px-6 md:pt-8 md:pb-12"
      >
        <div className="mx-auto max-w-4xl">
          <Link href="/" className="inline-flex min-h-10 items-center gap-2 rounded-full bg-white/10 px-4 text-sm font-bold">
            <IconBack width={16} height={16} strokeWidth={2.4} /> Volver
          </Link>
          <div className="mt-7 flex items-center gap-4">
            <CompanyAvatar name={a.company} size={52} status={a.status} />
            <div className="min-w-0">
              <p className="eyebrow text-white/60">{a.company}</p>
              {a.needsFollowUp && (
                <span
                  className="mt-1.5 inline-block rounded-full px-3 py-1 text-xs font-bold"
                  style={{ background: "var(--ink-accent)", color: "#000" }}
                >
                  Toca escribirles
                </span>
              )}
            </div>
          </div>
          <motion.h1
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ type: "spring", stiffness: 220, damping: 24 }}
            className="cond mt-4 text-[2.8rem] md:text-[4.5rem]"
          >
            {a.position}
          </motion.h1>
          <div className="mt-7 max-w-md">
            <AnimatePresence mode="wait">
              <motion.div key={a.status} initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }}>
                <Steps status={a.status} onDark />
              </motion.div>
            </AnimatePresence>
          </div>
        </div>
      </motion.header>

      <div className="mx-auto max-w-4xl">
        <dl className="mt-4 grid grid-cols-2 gap-x-6 md:grid-cols-3">
          {facts.map(([k, v]) => (
            <div key={k} className="border-b border-line px-1 py-4">
              <dt className="eyebrow text-muted">{k}</dt>
              <dd className="mt-1 text-lg font-bold">{v}</dd>
            </div>
          ))}
        </dl>

        <div className="mt-5 flex flex-wrap gap-2">
          {a.url && (
            <a href={a.url} target="_blank" rel="noopener noreferrer" className="btn btn-soft btn-sm">
              <IconLink width={17} height={17} /> Ver oferta
            </a>
          )}
          {cal && (
            <a href={cal} target="_blank" rel="noopener noreferrer" className="btn btn-soft btn-sm">
              <IconCalendar width={17} height={17} /> Google Calendar
            </a>
          )}
          <button onClick={() => setEditing((e) => !e)} className="btn btn-soft btn-sm">
            {editing ? "Cancelar" : "Editar"}
          </button>
        </div>

      {editing ? (
        <section className="mt-6 rounded-2xl border border-line p-6 md:p-8">
          <ApplicationForm initial={a} submitLabel="Guardar cambios" onSubmit={save} />
        </section>
      ) : (
        <>
          {/* ---------- siguiente paso ---------- */}
          {a.allowedNext.length > 0 ? (
            <section>
              <SectionTitle>¿Qué ha pasado?</SectionTitle>
              <div className="grid gap-3 sm:grid-cols-2">
                {a.allowedNext.map((s, i) => (
                  <motion.button
                    key={s}
                    data-s={s}
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: i * 0.05 }}
                    whileHover={{ y: -3 }}
                    whileTap={{ scale: 0.96 }}
                    onClick={() => move(s)}
                    disabled={moving !== null}
                    className="flex min-h-16 items-center gap-4 rounded-2xl border-2 px-5 text-left text-[1.02rem] font-bold transition-colors hover:bg-[var(--cb)] disabled:opacity-60"
                    style={{ borderColor: "var(--c)", color: "var(--c)" }}
                  >
                    <span className="size-3 shrink-0 rounded-full" style={{ background: "var(--c)" }} />
                    {moving === s ? "Guardando…" : s === a.status ? "Otra ronda de entrevista" : STATUS_ACTION[s]}
                  </motion.button>
                ))}
              </div>
              <input
                value={note}
                onChange={(e) => setNote(e.target.value)}
                maxLength={500}
                placeholder="Añade una nota (opcional): «entrevista con el CTO»…"
                className="field mt-3 rounded-full"
              />
              {actionError && <ErrorNote>{actionError}</ErrorNote>}
            </section>
          ) : (
            <p className="mt-8 rounded-2xl bg-surface-2 px-5 py-4 font-semibold text-text-2">
              Candidatura cerrada. Se queda guardada para tus estadísticas.
            </p>
          )}

          {/* ---------- notas ---------- */}
          {a.notes && (
            <section>
              <SectionTitle>Notas</SectionTitle>
              <p className="rounded-2xl border border-line p-5 leading-relaxed whitespace-pre-line text-text-2">{a.notes}</p>
            </section>
          )}

          {/* ---------- historial ---------- */}
          <section>
            <SectionTitle count={a.history.length}>Historial</SectionTitle>
            <ol className="pl-1">
              {[...a.history].reverse().map((h, i) => (
                <motion.li
                  key={`${h.at}-${i}`}
                  initial={{ opacity: 0, x: -10 }}
                  animate={{ opacity: 1, x: 0 }}
                  transition={{ delay: i * 0.05 }}
                  className="relative flex gap-4 pb-5 last:pb-0"
                >
                  {i < a.history.length - 1 && <span className="absolute top-6 bottom-0 left-[0.4rem] w-0.5 bg-line" />}
                  <span data-s={h.to} className="z-10 mt-1.5 size-3.5 shrink-0 rounded-full" style={{ background: "var(--c)" }} />
                  <div>
                    <p className="eyebrow" data-s={h.to} style={{ color: "var(--c)" }}>
                      {STATUS_LABEL[h.to]}
                    </p>
                    <p className="text-sm text-muted">{shortDate(h.at.slice(0, 10))}</p>
                    {h.note && <p className="mt-1 text-text-2">{h.note}</p>}
                  </div>
                </motion.li>
              ))}
            </ol>
          </section>

          <div className="mt-10 flex justify-center">
            <button onClick={remove} className="btn btn-sm font-bold text-[var(--st-rejected)]">
              Borrar candidatura
            </button>
          </div>
        </>
      )}
      </div>
    </article>
  );
}
