"use client";

import { AnimatePresence, motion } from "motion/react";
import Link from "next/link";
import { useMemo, useState } from "react";
import useSWR from "swr";
import { AdCard } from "@/components/AdCard";
import { IconBell, IconSearch } from "@/components/icons";
import { Empty, ErrorNote, Skeleton } from "@/components/ui";
import { fetcher } from "@/lib/api";
import { ACTIVE_ORDER, CLOSED } from "@/lib/format";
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
    <div className="mx-auto max-w-4xl">
      {/* ---------- saludo ---------- */}
      <header className="pt-8 md:pt-12">
        <motion.h1
          initial={{ opacity: 0, y: 14 }}
          animate={{ opacity: 1, y: 0 }}
          className="font-display text-[2.6rem] leading-[1.05] font-extrabold md:text-6xl"
        >
          Hola{me ? `, ${me.name}` : ""}{" "}
          <motion.span
            className="inline-block origin-[70%_70%]"
            animate={{ rotate: [0, 18, -8, 18, 0] }}
            transition={{ duration: 1.4, delay: 0.4 }}
          >
            👋
          </motion.span>
        </motion.h1>
      </header>

      {error && <ErrorNote>No se han podido cargar tus candidaturas: {error.message}</ErrorNote>}

      {/* ---------- pestañas (los recuadros de color) ---------- */}
      {all.length > 0 && (
        <div className="mt-6 grid grid-cols-3 gap-3">
          <Tile label="En marcha" value={count("active")} s="APPLIED" active={tab === "active"} onClick={() => setTab("active")} i={0} />
          <Tile label="Entrevistas" value={count("interviews")} s="INTERVIEW" active={tab === "interviews"} onClick={() => setTab("interviews")} i={1} />
          <Tile label="Cerradas" value={count("closed")} s="WITHDRAWN" active={tab === "closed"} onClick={() => setTab("closed")} i={2} />
        </div>
      )}

      {/* ---------- aviso de seguimiento: una sola línea ---------- */}
      {followUps > 0 && (
        <motion.button
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.15 }}
          whileTap={{ scale: 0.98 }}
          onClick={() => setTab(tab === "followups" ? "active" : "followups")}
          className={`mt-4 flex w-full items-center gap-3 rounded-full px-5 py-3.5 text-left font-bold transition-colors ${
            tab === "followups" ? "bg-primary text-primary-ink" : "bg-primary-soft text-primary"
          }`}
        >
          <IconBell width={20} height={20} strokeWidth={2.4} />
          <span className="flex-1">
            {followUps === 1 ? "1 empresa espera tu mensaje" : `${followUps} empresas esperan tu mensaje`}
          </span>
          <span className="text-sm">{tab === "followups" ? "Ver todas" : "Ver"}</span>
        </motion.button>
      )}

      {/* ---------- buscar + portal ---------- */}
      {all.length > 0 && (
        <div className="mt-6 flex gap-2">
          <label className="relative flex-1">
            <IconSearch className="absolute top-1/2 left-4 -translate-y-1/2 text-muted" width={20} height={20} />
            <input
              value={q}
              onChange={(e) => setQ(e.target.value)}
              placeholder="Buscar"
              enterKeyHint="search"
              className="field rounded-full pl-12"
              type="search"
            />
          </label>
          <select
            value={source}
            onChange={(e) => setSource(e.target.value)}
            aria-label="Filtrar por portal"
            className="field w-auto max-w-[45%] cursor-pointer rounded-full font-semibold"
          >
            <option value="">Todos los portales</option>
            {sources.map((s) => (
              <option key={s} value={s}>
                {s}
              </option>
            ))}
          </select>
        </div>
      )}

      {isLoading && <Skeleton rows={4} />}

      {!isLoading && all.length === 0 && (
        <Empty emoji="📭" title="Aún no tienes candidaturas">
          <p>Pega el enlace de una oferta y Postula la rellena por ti.</p>
          <Link href="/nueva" className="btn btn-primary mt-6">
            Añadir la primera
          </Link>
        </Empty>
      )}

      {!isLoading && all.length > 0 && shown.length === 0 && (
        <Empty emoji="🔍" title="Nada por aquí">
          <p>Ninguna candidatura coincide.</p>
        </Empty>
      )}

      <motion.div layout className="mt-4 grid grid-cols-1 gap-3 md:grid-cols-2">
        <AnimatePresence mode="popLayout">
          {shown.map((a, i) => (
            <AdCard key={a.id} a={a} index={i} />
          ))}
        </AnimatePresence>
      </motion.div>
    </div>
  );
}

function Tile({
  label,
  value,
  s,
  active,
  onClick,
  i,
}: {
  label: string;
  value: number;
  s: Status;
  active: boolean;
  onClick: () => void;
  i: number;
}) {
  return (
    <motion.button
      data-s={s}
      onClick={onClick}
      aria-pressed={active}
      initial={{ opacity: 0, y: 14 }}
      animate={{ opacity: 1, y: 0, scale: active ? 1 : 0.97 }}
      transition={{ delay: 0.05 * i, type: "spring", stiffness: 300, damping: 24 }}
      whileTap={{ scale: 0.94 }}
      className="rounded-[1.5rem] p-4 text-left transition-shadow"
      style={{
        background: "var(--cb)",
        color: "var(--c)",
        boxShadow: active ? "0 0 0 3px var(--c)" : "none",
      }}
    >
      <p className="font-display text-4xl leading-none font-extrabold tabular md:text-5xl">{value}</p>
      <p className="mt-1.5 text-[0.85rem] font-bold md:text-base">{label}</p>
    </motion.button>
  );
}
