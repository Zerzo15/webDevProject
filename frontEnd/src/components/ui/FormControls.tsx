import React from 'react';

interface FieldProps { label: string; error?: string; }

export const Input = React.forwardRef<HTMLInputElement, React.InputHTMLAttributes<HTMLInputElement> & FieldProps>(
  ({ label, error, className = '', ...props }, ref) => (
    <div className="flex flex-col gap-1">
      <label className="text-sm font-medium text-neutral-800">{label}</label>
      <input ref={ref} className={`min-h-[44px] px-3 border ${error ? 'border-red-600' : 'border-neutral-300'} focus:outline-none focus:border-black ${className}`} {...props} />
      {error && <span className="text-xs text-red-600">{error}</span>}
    </div>
  )
);

export const Select = React.forwardRef<HTMLSelectElement, React.SelectHTMLAttributes<HTMLSelectElement> & FieldProps>(
  ({ label, error, children, className = '', ...props }, ref) => (
    <div className="flex flex-col gap-1">
      <label className="text-sm font-medium text-neutral-800">{label}</label>
      <select ref={ref} className={`min-h-[44px] px-3 border bg-white ${error ? 'border-red-600' : 'border-neutral-300'} focus:outline-none focus:border-black ${className}`} {...props}>
        {children}
      </select>
      {error && <span className="text-xs text-red-600">{error}</span>}
    </div>
  )
);

export const Textarea = React.forwardRef<HTMLTextAreaElement, React.TextareaHTMLAttributes<HTMLTextAreaElement> & FieldProps>(
  ({ label, error, className = '', ...props }, ref) => (
    <div className="flex flex-col gap-1">
      <label className="text-sm font-medium text-neutral-800">{label}</label>
      <textarea ref={ref} rows={3} className={`p-3 border ${error ? 'border-red-600' : 'border-neutral-300'} focus:outline-none focus:border-black ${className}`} {...props} />
      {error && <span className="text-xs text-red-600">{error}</span>}
    </div>
  )
);

export const Checkbox = React.forwardRef<HTMLInputElement, React.InputHTMLAttributes<HTMLInputElement> & { label: string }>(
  ({ label, ...props }, ref) => (
    <label className="inline-flex items-center gap-2.5 min-h-[44px] cursor-pointer select-none">
      <input ref={ref} type="checkbox" className="w-5 h-5 accent-[#e60012]" {...props} />
      <span className="text-sm text-neutral-800">{label}</span>
    </label>
  )
);