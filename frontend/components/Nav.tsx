"use client";

import { motion } from "motion/react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { IconBoard, IconChart, IconCog, IconPlus, IconSearch } from "./icons";

const items = [
  { href: "/", label: "Inicio", Icon: IconBoard },
  { href: "/buscar", label: "Buscar", Icon: IconSearch },
  { href: "/nueva", label: "Nueva", Icon: IconPlus, primary: true },
  { href: "/datos", label: "Datos", Icon: IconChart },
  { href: "/ajustes", label: "Ajustes", Icon: IconCog },
];

function isActive(pathname: string, href: string) {
  return href === "/" ? pathname === "/" || pathname.startsWith("/c/") : pathname.startsWith(href);
}

export function Logo({ className = "" }: { className?: string }) {
  return (
    <span className={`font-display inline-flex items-center gap-2 font-extrabold ${className}`}>
      <span className="grid size-9 place-items-center rounded-xl bg-primary text-lg text-primary-ink">P</span>
      Postula
    </span>
  );
}

/** Escritorio: barra superior con pestañas. Móvil: barra inferior como una app nativa. */
export function Nav() {
  const pathname = usePathname();
  // la ventanita de "Guardar en Postula" va sin barras, más limpia
  if (pathname.startsWith("/compartir")) return null;

  return (
    <>
      <header className="sticky top-0 z-30 hidden border-b border-line bg-bg/80 backdrop-blur-xl md:block">
        <div className="mx-auto flex h-18 max-w-6xl items-center justify-between px-6">
          <Link href="/">
            <Logo className="text-2xl" />
          </Link>
          <nav className="flex items-center gap-1 rounded-full bg-surface-2 p-1">
            {items
              .filter((i) => !i.primary)
              .map(({ href, label, Icon }) => {
                const active = isActive(pathname, href);
                return (
                  <Link
                    key={href}
                    href={href}
                    className={`relative flex items-center gap-2 rounded-full px-4 py-2.5 text-[0.95rem] font-bold transition-colors ${
                      active ? "text-text" : "text-text-2 hover:text-text"
                    }`}
                  >
                    {active && (
                      <motion.span
                        layoutId="nav-desktop"
                        className="absolute inset-0 rounded-full bg-surface shadow-[var(--shadow-sm)]"
                        transition={{ type: "spring", stiffness: 400, damping: 32 }}
                      />
                    )}
                    <Icon className="relative" width={19} height={19} />
                    <span className="relative">{label}</span>
                  </Link>
                );
              })}
          </nav>
          <Link href="/nueva" className="btn btn-primary">
            <IconPlus width={20} height={20} strokeWidth={2.4} /> Nueva
          </Link>
        </div>
      </header>

      <nav
        className="safe-bottom fixed inset-x-3 bottom-3 z-30 rounded-[2rem] border border-line bg-surface/90 shadow-[var(--shadow-lg)] backdrop-blur-xl md:hidden"
        aria-label="Navegación principal"
      >
        <ul className="grid grid-cols-5 px-1 pt-1">
          {items.map(({ href, label, Icon, primary }) => {
            const active = isActive(pathname, href);
            return (
              <li key={href} className="flex justify-center">
                {primary ? (
                  <Link href={href} aria-label={label} className="-mt-6">
                    <motion.span
                      whileTap={{ scale: 0.88, rotate: 90 }}
                      className="grid size-16 place-items-center rounded-full bg-primary text-primary-ink shadow-[0_12px_24px_-8px_var(--primary)] ring-[5px] ring-bg"
                    >
                      <Icon width={30} height={30} strokeWidth={2.4} />
                    </motion.span>
                  </Link>
                ) : (
                  <Link
                    href={href}
                    className={`relative flex w-full flex-col items-center gap-1 py-2 text-[0.72rem] font-bold ${
                      active ? "text-primary" : "text-muted"
                    }`}
                  >
                    {active && (
                      <motion.span
                        layoutId="nav-mobile"
                        className="absolute inset-x-2 inset-y-0.5 rounded-2xl bg-primary-soft"
                        transition={{ type: "spring", stiffness: 420, damping: 32 }}
                      />
                    )}
                    <Icon className="relative" width={24} height={24} strokeWidth={active ? 2.3 : 1.9} />
                    <span className="relative">{label}</span>
                  </Link>
                )}
              </li>
            );
          })}
        </ul>
      </nav>
    </>
  );
}
