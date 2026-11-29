"use client";

import { motion } from "motion/react";
import Link from "next/link";
import { MODALITY_LABEL, salary } from "@/lib/format";
import type { ApplicationSummary } from "@/lib/types";
import { CompanyAvatar, Steps } from "./ui";

const MotionLink = motion.create(Link);

function daysSince(iso: string | null | undefined): number | null {
  if (!iso) return null;
  const [y, m, d] = iso.slice(0, 10).split("-").map(Number);
  const now = new Date();
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  return Math.max(0, Math.round((today - new Date(y, m - 1, d).getTime()) / 86_400_000));
}

/** Fila de la lista: quién, qué puesto, en qué fase va y cuánto lleva parada. */
export function AdCard({ a, index = 0 }: { a: ApplicationSummary; index?: number }) {
  const days = a.needsFollowUp ? daysSince(a.appliedAt ?? a.updatedAt) : daysSince(a.updatedAt);
  const meta = [a.company, a.location, a.modality && MODALITY_LABEL[a.modality], salary(a.salaryMin, a.salaryMax)]
    .filter(Boolean)
    .join(" · ");

  return (
    <MotionLink
      href={`/c/${a.id}`}
      layout
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, x: -12 }}
      transition={{ type: "spring", stiffness: 320, damping: 30, delay: Math.min(index, 10) * 0.03 }}
      className="grid grid-cols-[auto_1fr_auto] items-center gap-4 border-b border-line px-2 py-4 transition-colors hover:bg-surface-2/60 md:grid-cols-[auto_1.3fr_1fr_8rem] md:gap-6 md:rounded-xl md:px-3"
    >
      <CompanyAvatar name={a.company} status={a.status} size={46} />
      <div className="min-w-0">
        <p className="line-clamp-2 text-[1.05rem] leading-tight font-bold">{a.position}</p>
        <p className="mt-0.5 truncate text-[0.92rem] text-text-2">{meta}</p>
        <div className="mt-2.5 md:hidden">
          <Steps status={a.status} />
        </div>
      </div>
      <div className="hidden md:block">
        <Steps status={a.status} />
      </div>
      {days !== null ? (
        <div className={`text-right ${a.needsFollowUp ? "text-primary" : ""}`}>
          <p className="font-bold whitespace-nowrap tabular">{days === 1 ? "1 día" : `${days} días`}</p>
          <p className={`hidden text-xs sm:block ${a.needsFollowUp ? "font-semibold" : "text-muted"}`}>
            {a.needsFollowUp ? "sin respuesta" : "desde el último paso"}
          </p>
        </div>
      ) : (
        <span />
      )}
    </MotionLink>
  );
}
