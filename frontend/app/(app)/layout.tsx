import { Suspense } from "react";
import { Nav } from "@/components/Nav";

export default function AppLayout({ children }: LayoutProps<"/">) {
  return (
    <>
      {/* Suspense: Nav y las páginas leen la URL (usePathname/useParams), que es dato de petición */}
      <Suspense fallback={null}>
        <Nav />
      </Suspense>
      <main className="mx-auto max-w-6xl px-4 pb-36 md:px-6 md:pb-16">
        <Suspense fallback={<div className="band mx-[calc(50%-50vw)] h-64 animate-pulse" />}>{children}</Suspense>
      </main>
    </>
  );
}
