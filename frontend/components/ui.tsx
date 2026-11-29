"use client";

import { motion } from "motion/react";
import type { ReactNode } from "react";
import { STATUS_LABEL, sourceColor } from "@/lib/format";
import type { Status } from "@/lib/types";

export function StatusPill({ status, big = false }: { status: Status; big?: boolean }) {
  return (
    <span data-s={status} className={`pill eyebrow ${big ? "px-4 py-2 !text-sm" : ""}`}>
      {STATUS_LABEL[status]}
    </span>
  );
}

/** Las 4 fases del proceso, en orden. */
export const STEPS: Status[] = ["APPLIED", "INTERVIEW", "TECHNICAL_TEST", "OFFER"];

function stepIndex(s: Status): number {
  if (s === "ACCEPTED") return 4;
  if (s === "SAVED" || s === "REJECTED" || s === "WITHDRAWN") return 0;
  return STEPS.indexOf(s) + 1;
}

/** Barra de progreso de 4 tramos con el nombre de la fase debajo. */
export function Steps({ status, label = true, onDark = false }: { status: Status; label?: boolean; onDark?: boolean }) {
  const n = stepIndex(status);
  return (
    <div data-s={status}>
      <div className="flex gap-1.5" aria-hidden>
        {STEPS.map((_, i) => (
          <motion.span
            key={i}
            className="h-2 flex-1 rounded-full"
            initial={false}
            animate={{ background: i < n ? "var(--c)" : onDark ? "rgba(255,255,255,0.14)" : "var(--surface-2)" }}
            transition={{ duration: 0.35, delay: i * 0.05 }}
          />
        ))}
      </div>
      {label && (
        <p className="eyebrow mt-2" style={{ color: "var(--c)" }}>
          {STATUS_LABEL[status]}
        </p>
      )}
    </div>
  );
}

export function SourceTag({ name, className = "" }: { name: string | null; className?: string }) {
  return (
    <span className={`inline-flex items-center gap-1.5 font-semibold ${className}`}>
      <span className="size-2.5 rounded-full" style={{ background: sourceColor(name) }} aria-hidden />
      {name ?? "Sin portal"}
    </span>
  );
}

/** Cuadrado con la inicial de la empresa, del color de la fase en la que está. */
export function CompanyAvatar({ name, size = 48, status }: { name: string; size?: number; status?: Status }) {
  const letter = name.replace(/[^\p{L}\p{N}]/gu, "").charAt(0).toUpperCase() || "?";
  return (
    <span
      aria-hidden
      data-s={status}
      className="cond grid shrink-0 place-items-center"
      style={{
        width: size,
        height: size,
        borderRadius: size * 0.27,
        background: status ? "var(--c)" : "var(--ink)",
        color: status ? "var(--bg)" : "var(--ink-text)",
        fontSize: size * 0.5,
        lineHeight: 1,
      }}
    >
      {letter}
    </span>
  );
}

export function PageTitle({ children, subtitle }: { children: ReactNode; subtitle?: ReactNode }) {
  return (
    <motion.header
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ type: "spring", stiffness: 260, damping: 24 }}
      className="band mx-[calc(50%-50vw)] mb-8 px-[calc(50vw-50%)] pt-9 pb-10 md:pt-12 md:pb-12"
    >
      <div>
        <h1 className="cond text-[3.4rem] md:text-[5.6rem]">{children}</h1>
        {subtitle && <p className="mt-3 max-w-2xl text-lg text-white/65 [&_strong]:text-white">{subtitle}</p>}
      </div>
    </motion.header>
  );
}

export function SectionTitle({ children, count, right }: { children: ReactNode; count?: number; right?: ReactNode }) {
  return (
    <div className="mt-10 mb-4 flex items-center justify-between gap-3">
      <h2 className="cond flex items-baseline gap-2.5 text-3xl md:text-4xl">
        {children}
        {count !== undefined && <span className="text-muted">{count}</span>}
      </h2>
      {right}
    </div>
  );
}

export function Empty({ title, children }: { emoji?: string; title: string; children?: ReactNode }) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      className="mt-6 rounded-2xl border border-dashed border-line px-6 py-14 text-center"
    >
      <p className="cond text-4xl">{title}</p>
      {children && <div className="mx-auto mt-2 max-w-md text-text-2">{children}</div>}
    </motion.div>
  );
}

export function Skeleton({ rows = 3 }: { rows?: number }) {
  return (
    <div className="mt-6 grid gap-3" aria-busy>
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="h-20 animate-pulse rounded-xl bg-surface-2" />
      ))}
    </div>
  );
}

export function ErrorNote({ children }: { children: ReactNode }) {
  return (
    <motion.p
      initial={{ opacity: 0, y: -4 }}
      animate={{ opacity: 1, y: 0 }}
      role="alert"
      data-s="REJECTED"
      className="mt-3 rounded-2xl px-4 py-3 text-sm font-semibold"
      style={{ background: "var(--cb)", color: "var(--c)" }}
    >
      {children}
    </motion.p>
  );
}

/** Botón con rebote al pulsar. */
export function Tap({
  children,
  className = "",
  ...props
}: React.ComponentProps<typeof motion.button>) {
  return (
    <motion.button whileTap={{ scale: 0.95 }} whileHover={{ y: -1 }} className={className} {...props}>
      {children}
    </motion.button>
  );
}

/** Control segmentado con la "píldora" activa deslizándose entre opciones. */
export function Segmented<T extends string>({
  id,
  value,
  options,
  onChange,
}: {
  id: string;
  value: T;
  options: { value: T; label: ReactNode }[];
  onChange: (v: T) => void;
}) {
  return (
    <div className="segmented">
      {options.map((o) => (
        <button key={o.value} type="button" aria-pressed={value === o.value} onClick={() => onChange(o.value)}>
          {value === o.value && (
            <motion.span
              layoutId={`seg-${id}`}
              className="absolute inset-0 rounded-full bg-surface shadow-[var(--shadow-sm)]"
              transition={{ type: "spring", stiffness: 420, damping: 34 }}
            />
          )}
          <span className="relative">{o.label}</span>
        </button>
      ))}
    </div>
  );
}
