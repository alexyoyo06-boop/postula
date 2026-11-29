"use client";

import { motion } from "motion/react";
import type { ReactNode } from "react";
import { STATUS_LABEL, sourceColor } from "@/lib/format";
import type { Status } from "@/lib/types";

export function StatusPill({ status, big = false }: { status: Status; big?: boolean }) {
  return (
    <span data-s={status} className={`pill ${big ? "px-4 py-2 text-base" : ""}`}>
      <span className="pill-dot" />
      {STATUS_LABEL[status]}
    </span>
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

const AVATAR_COLORS = [
  ["#ffe1d6", "#c2410c"],
  ["#dbe7ff", "#1d4ed8"],
  ["#d9f5e8", "#047857"],
  ["#efe4ff", "#6d28d9"],
  ["#ffefc2", "#a16207"],
  ["#ffe0ec", "#be185d"],
  ["#d6f3f7", "#0e7490"],
];

/** Cuadradito con la inicial de la empresa; el color sale del nombre, así siempre es el mismo. */
export function CompanyAvatar({ name, size = 48 }: { name: string; size?: number }) {
  let h = 0;
  for (const ch of name) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
  const [bg, fg] = AVATAR_COLORS[h % AVATAR_COLORS.length];
  const letter = name.replace(/[^\p{L}\p{N}]/gu, "").charAt(0).toUpperCase() || "?";
  return (
    <span
      aria-hidden
      className="font-display grid shrink-0 place-items-center rounded-2xl font-extrabold"
      style={{ width: size, height: size, background: bg, color: fg, fontSize: size * 0.45 }}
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
      className="pt-8 md:pt-12"
    >
      <h1 className="font-display text-[2.4rem] leading-[1.05] font-extrabold md:text-6xl">{children}</h1>
      {subtitle && <p className="mt-2 text-lg text-text-2">{subtitle}</p>}
    </motion.header>
  );
}

export function SectionTitle({ children, count, right }: { children: ReactNode; count?: number; right?: ReactNode }) {
  return (
    <div className="mt-10 mb-4 flex items-center justify-between gap-3">
      <h2 className="font-display flex items-center gap-2.5 text-2xl font-bold">
        {children}
        {count !== undefined && (
          <span className="grid h-7 min-w-7 place-items-center rounded-full bg-surface-2 px-2 text-sm font-bold text-text-2">
            {count}
          </span>
        )}
      </h2>
      {right}
    </div>
  );
}

export function Empty({ emoji, title, children }: { emoji: string; title: string; children?: ReactNode }) {
  return (
    <motion.div
      initial={{ opacity: 0, scale: 0.96 }}
      animate={{ opacity: 1, scale: 1 }}
      className="card mt-6 px-6 py-12 text-center"
    >
      <motion.div
        className="text-6xl"
        animate={{ rotate: [0, -8, 8, 0] }}
        transition={{ duration: 1.2, repeat: Infinity, repeatDelay: 2.5 }}
      >
        {emoji}
      </motion.div>
      <p className="font-display mt-4 text-2xl font-bold">{title}</p>
      {children && <div className="mx-auto mt-2 max-w-md text-text-2">{children}</div>}
    </motion.div>
  );
}

export function Skeleton({ rows = 3 }: { rows?: number }) {
  return (
    <div className="mt-6 grid gap-4 md:grid-cols-2 lg:grid-cols-3" aria-busy>
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="card h-44 animate-pulse" />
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
