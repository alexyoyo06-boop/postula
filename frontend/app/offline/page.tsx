export const metadata = { title: "Sin conexión" };

export default function Offline() {
  return (
    <main className="mx-auto grid min-h-dvh max-w-md place-items-center px-6 text-center">
      <div className="card w-full p-8">
        <div className="text-6xl">📡</div>
        <p className="font-display mt-4 text-3xl font-extrabold">Sin conexión</p>
        <p className="mt-2 text-text-2">Comprueba tu internet y vuelve a intentarlo.</p>
      </div>
    </main>
  );
}
