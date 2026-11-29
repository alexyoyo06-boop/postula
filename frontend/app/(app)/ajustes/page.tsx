"use client";

import { AnimatePresence, motion } from "motion/react";
import { useRef, useState } from "react";
import useSWR, { mutate as globalMutate } from "swr";
import { BookmarkletCard } from "@/components/BookmarkletCard";
import { ErrorNote, PageTitle, SectionTitle } from "@/components/ui";
import { ApiError, api, del, fetcher, post } from "@/lib/api";
import type { User } from "@/lib/types";

interface InfoJobsStatus {
  configured: boolean;
  connected: boolean;
  lastSyncAt: string | null;
}

interface ImportSummary {
  created: number;
  updated: number;
  unchanged: number;
}

const refreshAll = () =>
  globalMutate((k) => typeof k === "string" && (k.startsWith("applications") || k === "stats"));

function summaryText(s: ImportSummary) {
  const parts = [];
  if (s.created) parts.push(`${s.created} nuevas`);
  if (s.updated) parts.push(`${s.updated} actualizadas`);
  if (s.unchanged) parts.push(`${s.unchanged} sin cambios`);
  return parts.length ? `✅ ${parts.join(" · ")}` : "✅ No había nada nuevo";
}

export default function SettingsPage() {
  const { data: me } = useSWR<User>("auth/me", fetcher);

  async function logout() {
    await fetch("/api/session", { method: "DELETE" });
    // recarga completa a propósito: vacía la caché de SWR con los datos del usuario anterior
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination
    window.location.href = "/login";
  }

  return (
    <div className="mx-auto max-w-2xl">
      <PageTitle>Ajustes</PageTitle>

      {me && (
        <motion.div initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} className="card mt-6 flex items-center gap-4 p-5">
          <span className="font-display grid size-14 place-items-center rounded-full bg-primary text-2xl font-extrabold text-primary-ink">
            {me.name.charAt(0).toUpperCase()}
          </span>
          <div className="min-w-0 flex-1">
            <p className="text-lg font-bold">{me.name}</p>
            <p className="truncate text-text-2">{me.email}</p>
          </div>
          <motion.button whileTap={{ scale: 0.95 }} onClick={logout} className="btn btn-soft btn-sm">
            Salir
          </motion.button>
        </motion.div>
      )}

      <SectionTitle>Guardar ofertas en un toque</SectionTitle>
      <div className="grid gap-4">
        <BookmarkletCard />
        <ActionCard
          emoji="📱"
          color="var(--st-applied-bg)"
          title="Desde el móvil"
          text={
            <>
              Instala Postula en tu móvil (menú del navegador → <strong>Añadir a pantalla de inicio</strong>). Después, en
              cualquier oferta de InfoJobs, LinkedIn o Indeed pulsa <strong>Compartir → Postula</strong>.
            </>
          }
        />
      </div>

      <SectionTitle>Conecta tus portales</SectionTitle>
      <div className="grid gap-4">
        <InfoJobsCard />
        <LinkedInCard />
      </div>

      <SectionTitle>Tus datos</SectionTitle>
      <div className="grid gap-4">
        <CsvCard />
        <ActionCard
          emoji="📅"
          title="Recordatorios en tu calendario"
          text="Descarga tus avisos de seguimiento y ábrelos con Google Calendar, Outlook o el calendario del móvil."
        >
          <a href="/api/b/applications/calendar.ics" className="btn btn-soft btn-sm">
            Descargar calendario
          </a>
        </ActionCard>
      </div>
    </div>
  );
}

function ActionCard({
  emoji,
  title,
  text,
  color,
  children,
}: {
  emoji: string;
  title: string;
  text: React.ReactNode;
  color?: string;
  children?: React.ReactNode;
}) {
  return (
    <motion.section initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} className="card p-5 md:p-6">
      <div className="flex items-start gap-4">
        <span
          className="grid size-12 shrink-0 place-items-center rounded-2xl text-2xl"
          style={{ background: color ?? "var(--surface-2)" }}
        >
          {emoji}
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="font-display text-xl font-bold">{title}</h3>
          <div className="mt-1 text-text-2">{text}</div>
        </div>
      </div>
      {children && <div className="mt-4 flex flex-wrap items-center gap-2">{children}</div>}
    </motion.section>
  );
}

function InfoJobsCard() {
  const { data: st, mutate } = useSWR<InfoJobsStatus>("integrations/infojobs", fetcher);
  const [busy, setBusy] = useState<string | null>(null);
  const [msg, setMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function run(which: string, fn: () => Promise<void>) {
    setBusy(which);
    setError(null);
    setMsg(null);
    try {
      await fn();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Algo ha fallado");
    } finally {
      setBusy(null);
    }
  }

  const connect = () =>
    run("connect", async () => {
      const { url } = await api<{ url: string }>("integrations/infojobs/authorize");
      window.location.href = url;
    });

  const sync = () =>
    run("sync", async () => {
      setMsg(summaryText(await post<ImportSummary>("integrations/infojobs/sync", {})));
      await mutate();
      refreshAll();
    });

  const disconnect = () =>
    run("disconnect", async () => {
      await del("integrations/infojobs");
      await mutate();
    });

  return (
    <ActionCard
      emoji="🟦"
      color="#dcecf7"
      title="InfoJobs"
      text={
        st?.connected ? (
          <>
            Conectado · se actualiza solo cada 6 horas.{" "}
            {st.lastSyncAt ? `Última vez: ${new Date(st.lastSyncAt).toLocaleString("es-ES", { dateStyle: "short", timeStyle: "short" })}.` : ""}
          </>
        ) : st && !st.configured ? (
          <>
            Falta configurar la app en el servidor (<code>INFOJOBS_CLIENT_ID</code>). Cuando esté, podrás traer todas tus
            inscripciones de InfoJobs con un botón.
          </>
        ) : (
          <>
            Trae todas tus inscripciones de InfoJobs con su estado (CV leído, en proceso, descartado). Después se
            actualiza solo cada 6 horas.
          </>
        )
      }
    >
      {st?.connected ? (
        <>
          <motion.button whileTap={{ scale: 0.95 }} onClick={sync} disabled={busy !== null} className="btn btn-primary btn-sm">
            {busy === "sync" ? "Sincronizando…" : "🔄 Sincronizar ahora"}
          </motion.button>
          <button onClick={disconnect} disabled={busy !== null} className="btn btn-soft btn-sm">
            Desconectar
          </button>
        </>
      ) : (
        <motion.button
          whileTap={{ scale: 0.95 }}
          onClick={connect}
          disabled={busy !== null || !st?.configured}
          className="btn btn-primary btn-sm"
        >
          {busy === "connect" ? "Abriendo InfoJobs…" : "Conectar con InfoJobs"}
        </motion.button>
      )}
      <AnimatePresence>{msg && <motion.span initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="font-semibold">{msg}</motion.span>}</AnimatePresence>
      {error && <div className="w-full"><ErrorNote>{error}</ErrorNote></div>}
    </ActionCard>
  );
}

function LinkedInCard() {
  const input = useRef<HTMLInputElement>(null);
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function upload(file: File) {
    setBusy(true);
    setError(null);
    setMsg(null);
    try {
      const form = new FormData();
      form.append("file", file);
      setMsg(summaryText(await api<ImportSummary>("integrations/linkedin/import", { method: "POST", body: form })));
      refreshAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "No se ha podido importar");
    } finally {
      setBusy(false);
      if (input.current) input.current.value = "";
    }
  }

  return (
    <ActionCard
      emoji="🔗"
      color="#dbe8f8"
      title="LinkedIn"
      text={
        <>
          LinkedIn no deja conectar apps, pero te da tus solicitudes en un archivo. Súbelo aquí y entran todas de golpe
          (sin duplicados).
        </>
      }
    >
      <input
        ref={input}
        type="file"
        accept=".zip,.csv"
        className="hidden"
        onChange={(e) => e.target.files?.[0] && upload(e.target.files[0])}
      />
      <motion.button whileTap={{ scale: 0.95 }} onClick={() => input.current?.click()} disabled={busy} className="btn btn-primary btn-sm">
        {busy ? "Importando…" : "📤 Subir archivo de LinkedIn"}
      </motion.button>
      <button onClick={() => setOpen((o) => !o)} className="btn btn-soft btn-sm">
        {open ? "Ocultar pasos" : "¿Cómo lo consigo?"}
      </button>
      {msg && <span className="font-semibold">{msg}</span>}
      {error && <div className="w-full"><ErrorNote>{error}</ErrorNote></div>}
      <AnimatePresence>
        {open && (
          <motion.ol
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: "auto" }}
            exit={{ opacity: 0, height: 0 }}
            className="grid w-full gap-2 overflow-hidden pt-2 text-[0.95rem]"
          >
            {[
              "En LinkedIn, toca tu foto → Ajustes y privacidad.",
              "Privacidad de datos → Obtener una copia de tus datos.",
              "Marca «Solicitudes de empleo» y pulsa Solicitar archivo.",
              "En unos minutos te llega un email con el ZIP. Súbelo aquí tal cual.",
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
    </ActionCard>
  );
}

function CsvCard() {
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  const [errors, setErrors] = useState<string[]>([]);

  async function upload(file: File) {
    setBusy(true);
    setMsg(null);
    setErrors([]);
    try {
      const form = new FormData();
      form.append("file", file);
      const res = await api<{ imported: number; errors: string[] }>("applications/import", { method: "POST", body: form });
      setMsg(`✅ ${res.imported} importadas`);
      setErrors(res.errors);
      refreshAll();
    } catch (err) {
      setErrors([err instanceof ApiError ? err.message : "No se ha podido importar"]);
    } finally {
      setBusy(false);
      if (input.current) input.current.value = "";
    }
  }

  return (
    <ActionCard
      emoji="📗"
      color="#d9f5e8"
      title="Excel"
      text="Descarga todo en un archivo que abre Excel o Google Sheets, o importa tu Excel antiguo (columnas: empresa, puesto, estado, fecha_envio…)."
    >
      <a href="/api/b/applications/export.csv" className="btn btn-soft btn-sm">
        ⬇️ Descargar
      </a>
      <input ref={input} type="file" accept=".csv,text/csv" className="hidden" onChange={(e) => e.target.files?.[0] && upload(e.target.files[0])} />
      <button onClick={() => input.current?.click()} disabled={busy} className="btn btn-soft btn-sm">
        {busy ? "Importando…" : "⬆️ Importar CSV"}
      </button>
      {msg && <span className="font-semibold">{msg}</span>}
      {errors.length > 0 && (
        <ul className="w-full text-sm text-[var(--st-rejected)]">
          {errors.slice(0, 5).map((e) => (
            <li key={e}>• {e}</li>
          ))}
        </ul>
      )}
    </ActionCard>
  );
}
