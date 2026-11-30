import React from 'react';

interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: 'primary' | 'secondary' | 'danger' | 'ghost';
  isLoading?: boolean;
}

export function Button({ variant = 'primary', isLoading, children, className = '', disabled, ...props }: ButtonProps) {
  const base = 'inline-flex items-center justify-center px-4 py-2.5 min-h-[44px] font-medium text-sm transition disabled:opacity-50 disabled:cursor-not-allowed';
  const styles = {
    primary: 'bg-[#e60012] text-white hover:brightness-90',
    secondary: 'border border-neutral-300 bg-white text-neutral-900 hover:bg-neutral-50',
    danger: 'bg-red-700 text-white hover:bg-red-800',
    ghost: 'text-neutral-700 hover:bg-neutral-100',
  };
  return (
    <button disabled={disabled || isLoading} className={`${base} ${styles[variant]} ${className}`} {...props}>
      {isLoading ? 'Loading...' : children}
    </button>
  );
}