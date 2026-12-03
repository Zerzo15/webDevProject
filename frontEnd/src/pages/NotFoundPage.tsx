import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <main className="mx-auto max-w-3xl p-6">
      <h1 className="text-2xl font-bold">Page not found</h1>
      <p className="mt-2 text-neutral-600">The requested page does not exist.</p>
      <Link to="/" className="mt-4 inline-block font-medium underline">
        Return home
      </Link>
    </main>
  );
}
