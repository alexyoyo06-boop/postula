"use client";

import { AnimatePresence, motion } from "motion/react";
import Link from "next/link";
import { useMemo, useState } from "react";
import useSWR from "swr";
import { AdCard } from "@/components/AdCard";
import { IconSearch } from "@/components/icons";
import { Empty, ErrorNote, Skeleton } from "@/components/ui";
import { fetcher } from "@/lib/api";
import { ACTIVE_ORDER, CLOSED, longToday } from "@/lib/format";
import type { ApplicationSummary, Page, Status, User } from "@/lib/types";

type Tab = "active" | "interviews" | "closed" | "followups";

const rank = (s: Status) => {
  const i = ACTIVE_ORDER.indexOf(s);
  return i === -1 ? 99 : i;
};

const inTab = (a: ApplicationSummary, tab: Tab) => {
  switch (tab) {
    case "active":
      return !CLOSED.includes(a.status);
    case "interviews":
      return a.status === "INTERVIEW" || a.status === "TECHNICAL_TEST" || a.status === "OFFER";
    case "closed":
      return CLOSED.includes(a.status);
    case "followups":
      return a.needsFollowUp;
  }
};

const plural = (n: number, one: string, many: string) => `${n} ${n === 1 ? one : many}`;

export default function HomePage() {
  const { data, error, isLoading } = useSWR<Page<ApplicationSummary>>("applications?size=500", fetcher);
  const { data: me } = useSWR<User>("auth/me", fetcher);
  const [tab, setTab] = useState<Tab>("active");
  const [source, setSource] = useState("");
  const [q, setQ] = useState("");

  const all = useMemo(() => data?.items ?? [], [data]);
  const sources = useMemo(() => [...new Set(all.map((a) => a.source ?? "Sin portal"))].sort(), [all]);
  const followUps = all.filter((a) => a.needsFollowUp).length;

  const shown = useMemo(() => {
    const needle = q.trim().toLowerCase();
    return all
      .filter((a) => inTab(a, tab))
      .filter((a) => !source || (a.source ?? "Sin portal") === source)
      .filter((a) => !needle || `${a.company} ${a.position}`.toLowerCase().includes(needle))
      .sort((a, b) => rank(a.status) - rank(b.status) || b.updatedAt.localeCompare(a.updatedAt));
  }, [all, tab, source, q]);

  const count = (t: Tab) => all.filter((a) => inTab(a, t)).length;

  return (
    <div>
      {/* ---------- banda negra: el resumen en grande ---------- */}
      <section className="band mx-[calc(50%-50vw)] px-4 pt-8 pb-10 md:px-6 md:pt-10 md:pb-12">
        <div className="mx-auto max-w-6xl">
          <motion.p initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="eyebrow text-white/50">
            {longToday()}
            {me ? ` · ${me.name}` : ""}
          </motion.p>
          <motion.h1
            initial={{ opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ type: "spring", stiffness: 200, damping: 24 }}
            className="cond mt-3 text-[3.4rem] sm:text-7xl md:text-[5.6rem]"
          >
            {count("active")} en marcha
            <br />
            <span style={{ color: "var(--ink-accent)" }}>{plural(count("interviews"), "entrevista", "entrevistas")}</span>{" "}
            <span className="whitespace-nowrap" style={{ color: "var(--ink-muted)" }}>· {plural(count("closed"), "cerrada", "cerradas")}</span>
          </motion.h1>

          {followUps > 0 && (
            <motion.button
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.15 }}
              whileTap={{ scale: 0.97 }}
              onClick={() => setTab(tab === "followups" ? "active" : "followups")}
              className="mt-7 inline-flex max-w-full items-center gap-3 rounded-full bg-white/10 py-2 pr-2 pl-5 text-left font-semibold"
            >
              <span className="size-2.5 shrink-0 rounded-full" style={{ background: "var(--ink-accent)" }} />
              <span>{followUps === 1 ? "1 empresa espera tu mensaje" : `${followUps} empresas esperan tu mensaje`}</span>
              <span className="shrink-0 rounded-full bg-white px-4 py-1.5 text-sm font-bold text-black">
                {tab === "followups" ? "Ver todas" : "Ver cuáles"}
              </span>
            </motion.button>
          )}
        </div>
      </section>

      {error && <ErrorNote>No se han podido cargar tus candidaturas: {error.message}</ErrorNote>}

      {/* ---------- pestañas + buscar ---------- */}
      {all.length > 0 && (
        <div className="mt-8 flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <div className="no-scrollbar -mx-4 flex gap-2 overflow-x-auto px-4 lg:mx-0 lg:px-0">
            <TabPill label="En marcha" value={count("active")} active={tab === "active"} onClick={() => setTab("active")} />
            <TabPill label="Entrevistas" value={count("interviews")} active={tab === "interviews"} onClick={() => setTab("interviews")} />
            <TabPill label="Cerradas" value={count("closed")} active={tab === "closed"} onClick={() => setTab("closed")} />
            {tab === "followups" && <TabPill label="Por escribir" value={followUps} active onClick={() => setTab("active")} />}
          </div>
          <div className="flex gap-2">
            <label className="relative flex-1 lg:w-72 lg:flex-none">
              <IconSearch className="absolute top-1/2 left-4 -translate-y-1/2 text-muted" width={19} height={19} />
              <input
                value={q}
                onChange={(e) => setQ(e.target.value)}
                placeholder="Buscar empresa o puesto"
                enterKeyHint="search"
                className="field min-h-12 rounded-full pl-11"
                type="search"
              />
            </label>
            <select
              value={source}
              onChange={(e) => setSource(e.target.value)}
              aria-label="Filtrar por portal"
              className="field hidden min-h-12 w-auto cursor-pointer rounded-full font-semibold sm:block"
            >
              <option value="">Todos los portales</option>
              {sources.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
          </div>
        </div>
      )}

      {isLoading && <Skeleton rows={5} />}

      {!isLoading && all.length === 0 && (
        <Empty title="Aún no tienes candidaturas">
          <p>Pega el enlace de una oferta y Postula la rellena por ti.</p>
          <Link href="/nueva" className="btn btn-primary mt-6">
            Añadir la primera
          </Link>
        </Empty>
      )}

      {!isLoading && all.length > 0 && shown.length === 0 && (
        <Empty title="Nada por aquí">
          <p>Ninguna candidatura coincide.</p>
        </Empty>
      )}

      <motion.div layout className="mt-4">
        <AnimatePresence mode="popLayout">
          {shown.map((a, i) => (
            <AdCard key={a.id} a={a} index={i} />
          ))}
        </AnimatePresence>
      </motion.div>
    </div>
  );
}

function TabPill({
  label,
  value,
  active,
  onClick,
}: {
  label: string;
  value: number;
  active: boolean;
  onClick: () => void;
}) {
  return (
    <motion.button
      onClick={onClick}
      aria-pressed={active}
      whileTap={{ scale: 0.95 }}
      className={`shrink-0 rounded-full border px-5 py-2.5 font-bold transition-colors ${
        active ? "border-text bg-text text-bg" : "border-line hover:border-text-2"
      }`}
    >
      {label}
      <span className="cond ml-2 text-lg leading-none">{value}</span>
    </motion.button>
  );
}
