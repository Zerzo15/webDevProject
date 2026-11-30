import React from 'react';
import { Button } from './Button';

export function Badge({ children, color = 'gray' }: { children: React.ReactNode; color?: 'gray' | 'green' | 'red' | 'amber' }) {
  const map = {
    gray: 'bg-neutral-100 text-neutral-800',
    green: 'bg-emerald-100 text-emerald-800',
    red: 'bg-red-100 text-red-800',
    amber: 'bg-amber-100 text-amber-800',
  };
  return <span className={`px-2.5 py-0.5 text-xs font-semibold rounded-full ${map[color]}`}>{children}</span>;
}

export function Spinner() {
  return <div className="w-6 h-6 border-2 border-neutral-300 border-t-[#e60012] rounded-full animate-spin" role="status" aria-label="Loading" />;
}

export function Skeleton({ className = 'h-6 w-full' }: { className?: string }) {
  return <div className={`bg-neutral-200 animate-pulse rounded ${className}`} />;
}

export function EmptyState({ title, description, actionLabel, onAction }: { title: string; description: string; actionLabel?: string; onAction?: () => void }) {
  return (
    <div className="py-12 px-4 text-center border border-dashed border-neutral-300 flex flex-col items-center gap-2">
      <h3 className="text-base font-semibold text-neutral-900">{title}</h3>
      <p className="text-sm text-neutral-500 max-w-md">{description}</p>
      {actionLabel && onAction && <Button variant="secondary" className="mt-2" onClick={onAction}>{actionLabel}</Button>}
    </div>
  );
}

export function Toast({ message }: { message: string | null }) {
  if (!message) return null;
  return (
    <div role="status" className="fixed bottom-6 left-1/2 -translate-x-1/2 z-50 bg-neutral-900 text-white px-5 py-3 text-sm shadow-lg">
      {message}
    </div>
  );
}