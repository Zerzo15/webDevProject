import React, { useId } from 'react';

interface FieldProps { label: string; error?: string; }

export const Input = React.forwardRef<HTMLInputElement, React.InputHTMLAttributes<HTMLInputElement> & FieldProps>(
  ({ label, error, id, className = '', 'aria-describedby': ariaDescribedBy, ...props }, ref) => {
    const generatedId = useId();
    const inputId = id ?? generatedId;
    const errorId = `${inputId}-error`;
    const describedBy = [ariaDescribedBy, error ? errorId : undefined].filter(Boolean).join(' ') || undefined;

    return (
      <div className="flex flex-col gap-1">
        <label htmlFor={inputId} className="text-sm font-medium text-neutral-800">{label}</label>
        <input
          ref={ref}
          id={inputId}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={`min-h-[44px] px-3 border ${error ? 'border-red-600' : 'border-neutral-300'} focus:outline-none focus:border-black ${className}`}
          {...props}
        />
        {error && <span id={errorId} className="text-xs text-red-600">{error}</span>}
      </div>
    );
  }
);

export const Select = React.forwardRef<HTMLSelectElement, React.SelectHTMLAttributes<HTMLSelectElement> & FieldProps>(
  ({ label, error, id, children, className = '', 'aria-describedby': ariaDescribedBy, ...props }, ref) => {
    const generatedId = useId();
    const selectId = id ?? generatedId;
    const errorId = `${selectId}-error`;
    const describedBy = [ariaDescribedBy, error ? errorId : undefined].filter(Boolean).join(' ') || undefined;

    return (
      <div className="flex flex-col gap-1">
        <label htmlFor={selectId} className="text-sm font-medium text-neutral-800">{label}</label>
        <select
          ref={ref}
          id={selectId}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={`min-h-[44px] px-3 border bg-white ${error ? 'border-red-600' : 'border-neutral-300'} focus:outline-none focus:border-black ${className}`}
          {...props}
        >
          {children}
        </select>
        {error && <span id={errorId} className="text-xs text-red-600">{error}</span>}
      </div>
    );
  }
);

export const Textarea = React.forwardRef<HTMLTextAreaElement, React.TextareaHTMLAttributes<HTMLTextAreaElement> & FieldProps>(
  ({ label, error, id, className = '', 'aria-describedby': ariaDescribedBy, ...props }, ref) => {
    const generatedId = useId();
    const textareaId = id ?? generatedId;
    const errorId = `${textareaId}-error`;
    const describedBy = [ariaDescribedBy, error ? errorId : undefined].filter(Boolean).join(' ') || undefined;

    return (
      <div className="flex flex-col gap-1">
        <label htmlFor={textareaId} className="text-sm font-medium text-neutral-800">{label}</label>
        <textarea
          ref={ref}
          id={textareaId}
          rows={3}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={`p-3 border ${error ? 'border-red-600' : 'border-neutral-300'} focus:outline-none focus:border-black ${className}`}
          {...props}
        />
        {error && <span id={errorId} className="text-xs text-red-600">{error}</span>}
      </div>
    );
  }
);

export const Checkbox = React.forwardRef<HTMLInputElement, React.InputHTMLAttributes<HTMLInputElement> & { label: string }>(
  ({ label, ...props }, ref) => (
    <label className="inline-flex items-center gap-2.5 min-h-[44px] cursor-pointer select-none">
      <input ref={ref} type="checkbox" className="w-5 h-5 accent-[#e60012]" {...props} />
      <span className="text-sm text-neutral-800">{label}</span>
    </label>
  )
);