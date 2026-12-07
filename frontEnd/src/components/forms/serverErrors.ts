import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';

/**
 * Server-side `errors` maps field name -> message. Attach each entry to the
 * matching react-hook-form field; returns the names that were applied.
 */
export function applyServerFieldErrors<T extends FieldValues>(
  errors: Record<string, string> | undefined,
  setError: UseFormSetError<T>,
): string[] {
  if (!errors) return [];
  const applied: string[] = [];
  for (const [field, message] of Object.entries(errors)) {
    setError(field as Path<T>, { type: 'server', message });
    applied.push(field);
  }
  return applied;
}
