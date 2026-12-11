import { Link } from 'react-router';

import type { Category } from '../../api/catalog';

/** Thẻ danh mục: ảnh sản phẩm làm nền; chưa có ảnh thì hiện thẻ chữ. Chữ đặt trong <span> vì index.css đặt font: inherit cho <a>. */
export function CategoryTile({ category, imageUrl }: { category: Category; imageUrl?: string }) {
  return (
    <Link
      to={`/products?categoryId=${category.id}`}
      className="group relative block aspect-[4/5] overflow-hidden border border-neutral-200 bg-neutral-100"
    >
      {imageUrl && (
        <img
          src={imageUrl}
          alt=""
          loading="lazy"
          className="absolute inset-0 h-full w-full object-cover transition duration-300 group-hover:scale-105"
        />
      )}
      <span
        className={`absolute inset-x-0 flex p-3 ${
          imageUrl
            ? 'bottom-0 h-1/2 items-end bg-gradient-to-t from-black/65 to-transparent text-white'
            : 'inset-y-0 items-center justify-center text-neutral-900'
        }`}
      >
        <span className="text-sm font-semibold">{category.name}</span>
      </span>
    </Link>
  );
}
