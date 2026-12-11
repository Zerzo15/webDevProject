import { Link } from 'react-router';

type WeloLogoProps = { onClick?: () => void; compact?: boolean };

/**
 * Logo WELO: wordmark một dòng trên khối đỏ, gạch đen dưới chân.
 * Chữ nằm trong <span> vì index.css đặt `font: inherit` cho thẻ <a>, làm mất class font của Tailwind.
 */
export function WeloLogo({ onClick, compact = false }: WeloLogoProps) {
  return (
    <Link
      to="/"
      onClick={onClick}
      aria-label="WELO – về trang chủ"
      className={`shrink-0 border-b-[3px] border-neutral-900 bg-[#e60012] text-white ${
        compact ? 'py-2 pl-3 pr-2' : 'py-2.5 pl-4 pr-3'
      }`}
    >
      <span className={`block font-extrabold leading-none tracking-[0.18em] ${compact ? 'text-base' : 'text-xl'}`}>
        WELO
      </span>
    </Link>
  );
}
