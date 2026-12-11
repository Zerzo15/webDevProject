import { useState, type FormEvent } from 'react';
import { useNavigate, useSearchParams } from 'react-router';
import { Search } from 'lucide-react';

type HeaderSearchProps = { className?: string; autoFocus?: boolean; onDone?: () => void };

/** Ô tìm kiếm: gửi từ khóa sang /products?keyword=... */
export function HeaderSearch({ className = '', autoFocus = false, onDone }: HeaderSearchProps) {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const keywordInUrl = searchParams.get('keyword') ?? '';
  const [value, setValue] = useState(keywordInUrl);
  const [prevKeyword, setPrevKeyword] = useState(keywordInUrl);
  // URL đổi từ nơi khác (bỏ chip lọc, nút Back) thì ô tìm kiếm theo URL.
  if (prevKeyword !== keywordInUrl) {
    setPrevKeyword(keywordInUrl);
    setValue(keywordInUrl);
  }

  const submit = (event: FormEvent) => {
    event.preventDefault();
    const keyword = value.trim();
    navigate(keyword ? `/products?keyword=${encodeURIComponent(keyword)}` : '/products');
    onDone?.();
  };

  return (
    <form
      role="search"
      onSubmit={submit}
      className={`flex h-11 items-center gap-2 rounded-full border border-neutral-300 bg-neutral-100 px-4 focus-within:border-neutral-900 focus-within:bg-white ${className}`}
    >
      <Search className="h-[18px] w-[18px] shrink-0 text-neutral-500" aria-hidden="true" />
      <input
        type="search"
        value={value}
        onChange={(event) => setValue(event.target.value)}
        placeholder="Tìm áo, quần, phụ kiện…"
        aria-label="Tìm kiếm sản phẩm"
        autoFocus={autoFocus}
        className="h-full min-w-0 flex-1 bg-transparent text-sm outline-none placeholder:text-neutral-500"
      />
    </form>
  );
}
