"use client";

import { motion } from "motion/react";
import Link from "next/link";
import type { ApplicationSummary } from "@/lib/types";
import { CompanyAvatar, StatusPill } from "./ui";

const MotionLink = motion.create(Link);

/** Fila sencilla: quién, qué puesto y en qué estado. El resto se ve al abrirla. */
export function AdCard({ a, index = 0 }: { a: ApplicationSummary; index?: number }) {
  return (
    <MotionLink
      href={`/c/${a.id}`}
      layout
      initial={{ opacity: 0, y: 14 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, scale: 0.96 }}
      transition={{ type: "spring", stiffness: 320, damping: 28, delay: Math.min(index, 8) * 0.035 }}
      whileHover={{ y: -3, boxShadow: "var(--shadow-lg)" }}
      whileTap={{ scale: 0.98 }}
      className="card flex items-center gap-4 p-4"
    >
      <span className="relative">
        <CompanyAvatar name={a.company} />
        {a.needsFollowUp && (
          <motion.span
            className="absolute -top-1 -right-1 size-4 rounded-full bg-primary ring-[3px] ring-surface"
            animate={{ scale: [1, 1.25, 1] }}
            transition={{ duration: 1.4, repeat: Infinity }}
            aria-label="Toca escribirles"
          />
        )}
      </span>
      <div className="min-w-0 flex-1">
        <p className="font-display line-clamp-2 text-lg leading-tight font-bold">{a.position}</p>
        <p className="truncate text-text-2">{a.company}</p>
        {/* en móvil el estado va debajo para que el puesto quepa entero */}
        <div className="mt-2 sm:hidden">
          <StatusPill status={a.status} />
        </div>
      </div>
      <div className="hidden shrink-0 sm:block">
        <StatusPill status={a.status} />
      </div>
    </MotionLink>
  );
}
