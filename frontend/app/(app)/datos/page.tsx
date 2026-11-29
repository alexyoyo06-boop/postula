"use client";

import { animate, motion, useInView, useMotionValue, useTransform } from "motion/react";
import { useEffect, useRef, useState } from "react";
import useSWR from "swr";
import { Empty, PageTitle, SectionTitle, SourceTag, StatusPill } from "@/components/ui";
import { fetcher } from "@/lib/api";
import { ACTIVE_ORDER, CLOSED, percent, shortDate } from "@/lib/format";
import type { Stats, Status } from "@/lib/types";

export default function StatsPage() {
  const { data: s, isLoading } = useSWR<Stats>("stats", fetcher);

  if (isLoading || !s) {
    return (
      <div className="mx-auto max-w-4xl">
        <PageTitle>Tus datos</PageTitle>
        <div className="card mt-6 h-72 animate-pulse" />
      </div>
    );
  }

  if (s.applied === 0) {
    return (
      <div className="mx-auto max-w-4xl">
        <PageTitle>Tus datos</PageTitle>
        <Empty emoji="📊" title="Aún no hay datos">
          <p>Cuando envíes tus primeras candidaturas verás aquí tu tasa de respuesta y qué portal te funciona mejor.</p>
        </Empty>
      </div>
    );
  }

  const responded = Math.round(s.responseRate * s.applied);
  const best = s.bySource.filter((x) => x.applied >= 2).sort((a, b) => b.responseRate - a.responseRate)[0];

  return (
    <div className="mx-auto max-w-4xl">
      <PageTitle
        subtitle={
          <>
            Te han contestado <strong className="text-text">{responded} de {s.applied}</strong> empresas
            {best && (
              <>
                {" "}· donde mejor te va es <strong className="text-primary">{best.source}</strong>
              </>
            )}
            .
          </>
        }
      >
        Tus datos
      </PageTitle>

      {/* ---------- cifras ---------- */}
      <div className="mt-7 grid grid-cols-2 gap-3 md:grid-cols-4">
        <Figure s="APPLIED" value={Math.round(s.responseRate * 100)} suffix="%" label="Te contestan" emoji="💬" i={0} />
        <Figure s="INTERVIEW" value={Math.round(s.interviewRate * 100)} suffix="%" label="Llegan a entrevista" emoji="🗣️" i={1} />
        <Figure s="OFFER" value={s.byStatus.OFFER + s.byStatus.ACCEPTED} label="Ofertas" emoji="🎉" i={2} />
        <Figure
          s="TECHNICAL_TEST"
          value={s.avgDaysToFirstResponse === null ? null : Math.round(s.avgDaysToFirstResponse)}
          suffix=" días"
          label="Tardan en contestar"
          emoji="⏱️"
          i={3}
        />
      </div>

      <WeeklyChart weekly={s.weekly} />

      {/* ---------- por portal ---------- */}
      <SectionTitle>¿Qué portal te funciona?</SectionTitle>
      <div className="card grid gap-5 p-5 md:p-6">
        {s.bySource.map((x, i) => (
          <div key={x.source}>
            <div className="mb-2 flex items-center justify-between gap-3">
              <SourceTag name={x.source === "Sin portal" ? null : x.source} />
              <span className="text-sm text-muted">
                {x.responded} de {x.applied} · <strong className="text-base text-text">{percent(x.responseRate)}</strong>
              </span>
            </div>
            <Bar ratio={x.responseRate} delay={i * 0.08} color={x.source === best?.source ? "var(--primary)" : "var(--text)"} />
          </div>
        ))}
        <p className="text-sm text-muted">Porcentaje de candidaturas enviadas que han tenido respuesta.</p>
      </div>

      {/* ---------- por estado ---------- */}
      <SectionTitle count={s.total}>¿Dónde está cada una?</SectionTitle>
      <div className="card grid gap-4 p-5 md:p-6">
        {[...ACTIVE_ORDER, ...CLOSED].map((st, i) => {
          const n = s.byStatus[st] ?? 0;
          const max = Math.max(...Object.values(s.byStatus), 1);
          return (
            <div key={st} className="grid grid-cols-[9.5rem_1fr_2rem] items-center gap-3" data-s={st}>
              <span>
                <StatusPill status={st as Status} />
              </span>
              <Bar ratio={n / max} delay={i * 0.05} color="var(--c)" thin />
              <span className="text-right font-bold tabular">{n}</span>
            </div>
          );
        })}
      </div>
    </div>
  );
}

/** Número que cuenta hacia arriba cuando aparece. */
function CountUp({ to }: { to: number }) {
  const ref = useRef<HTMLSpanElement>(null);
  const inView = useInView(ref, { once: true });
  const mv = useMotionValue(0);
  const rounded = useTransform(mv, (v) => Math.round(v).toString());
  useEffect(() => {
    if (!inView) return;
    const controls = animate(mv, to, { duration: 1.1, ease: [0.2, 0.8, 0.2, 1] });
    return () => controls.stop();
  }, [inView, to, mv]);
  return <motion.span ref={ref}>{rounded}</motion.span>;
}

function Figure({
  s,
  value,
  suffix = "",
  label,
  emoji,
  i,
}: {
  s: Status;
  value: number | null;
  suffix?: string;
  label: string;
  emoji: string;
  i: number;
}) {
  return (
    <motion.div
      data-s={s}
      initial={{ opacity: 0, y: 16 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ delay: i * 0.07, type: "spring", stiffness: 260, damping: 22 }}
      className="rounded-[1.6rem] p-5"
      style={{ background: "var(--cb)", color: "var(--c)" }}
    >
      <span className="text-2xl">{emoji}</span>
      <p className="font-display mt-2 text-4xl leading-none font-extrabold tabular md:text-5xl">
        {value === null ? "—" : <CountUp to={value} />}
        {value !== null && <span className="text-2xl">{suffix}</span>}
      </p>
      <p className="mt-2 font-bold">{label}</p>
    </motion.div>
  );
}

function Bar({ ratio, delay, color, thin = false }: { ratio: number; delay: number; color: string; thin?: boolean }) {
  return (
    <div className={`overflow-hidden rounded-full bg-surface-2 ${thin ? "h-3" : "h-4"}`}>
      <motion.div
        className="h-full rounded-full"
        style={{ background: color }}
        initial={{ width: 0 }}
        animate={{ width: `${Math.max(ratio * 100, ratio > 0 ? 4 : 0)}%` }}
        transition={{ delay, duration: 0.9, ease: [0.2, 0.8, 0.2, 1] }}
      />
    </div>
  );
}

/** Enviadas por semana: una sola serie, la semana actual resaltada. Hover/toque muestra el dato. */
function WeeklyChart({ weekly }: { weekly: Stats["weekly"] }) {
  const [hover, setHover] = useState<number | null>(null);
  const max = Math.max(...weekly.map((w) => w.count), 1);
  const total = weekly.reduce((acc, w) => acc + w.count, 0);
  const shown = hover !== null ? weekly[hover] : null;

  return (
    <section>
      <SectionTitle right={<span className="text-sm font-semibold text-muted">{total} en 12 semanas</span>}>
        Enviadas por semana
      </SectionTitle>
      <div className="card p-5 md:p-6">
        <p className="mb-4 h-6 font-semibold text-text-2" aria-live="polite">
          {shown ? (
            <>
              Semana del {shortDate(shown.weekStart)}:{" "}
              <strong className="text-text">
                {shown.count} {shown.count === 1 ? "enviada" : "enviadas"}
              </strong>
            </>
          ) : (
            <span className="text-muted">Toca una barra para ver el dato</span>
          )}
        </p>
        <div className="flex h-44 items-end gap-1.5 md:gap-2.5" role="img" aria-label="Candidaturas enviadas por semana">
          {weekly.map((w, i) => {
            const isLast = i === weekly.length - 1;
            return (
              <button
                key={w.weekStart}
                type="button"
                className="group flex h-full flex-1 flex-col items-center justify-end gap-2"
                onMouseEnter={() => setHover(i)}
                onMouseLeave={() => setHover(null)}
                onFocus={() => setHover(i)}
                onClick={() => setHover(i)}
                aria-label={`Semana del ${shortDate(w.weekStart)}: ${w.count}`}
              >
                <motion.div
                  className="w-full max-w-10 rounded-t-xl rounded-b-md"
                  style={{
                    background: isLast ? "var(--primary)" : "var(--text)",
                    opacity: hover === null || hover === i ? 1 : 0.3,
                    minHeight: w.count > 0 ? 8 : 3,
                  }}
                  initial={{ height: 0 }}
                  animate={{ height: `${(w.count / max) * 100}%` }}
                  transition={{ delay: i * 0.04, type: "spring", stiffness: 160, damping: 20 }}
                />
              </button>
            );
          })}
        </div>
        <div className="mt-2 flex gap-1.5 text-[0.7rem] font-semibold text-muted md:gap-2.5">
          {weekly.map((w, i) => (
            <span key={w.weekStart} className={`flex-1 text-center ${i === weekly.length - 1 ? "text-primary" : ""}`}>
              {i === weekly.length - 1 ? "Hoy" : i % 3 === 2 ? shortDate(w.weekStart) : ""}
            </span>
          ))}
        </div>
        <details className="mt-4 text-sm">
          <summary className="cursor-pointer font-semibold text-muted">Ver como tabla</summary>
          <table className="mt-2 w-full text-left tabular">
            <tbody>
              {weekly.map((w) => (
                <tr key={w.weekStart} className="border-t border-line">
                  <td className="py-1.5">Semana del {shortDate(w.weekStart)}</td>
                  <td className="py-1.5 text-right font-bold">{w.count}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </details>
      </div>
    </section>
  );
}
