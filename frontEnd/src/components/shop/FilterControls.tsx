import { useEffect, useState } from 'react';

import type { FilterOptions, Tag } from '../../api/catalog';
import {
  COLORS,
  PRICE_PRESETS,
  SIZE_GROUPS,
  groupSizes,
  swatchFor,
  type ProductFilters,
} from '../../pages/shop/productFilters';

/** Ghi chú: index.css đặt `font: inherit` cho button, nên cỡ chữ đặt trên <span> bên trong. */
const chipBase = 'inline-flex min-h-[40px] min-w-[44px] items-center justify-center gap-2 border px-3 transition';
const chipOn = 'border-neutral-900 bg-neutral-900 text-white';
const chipOff = 'border-neutral-300 bg-white text-neutral-900 hover:border-neutral-500';

export function FilterSection({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <fieldset className="border-t border-neutral-200 py-4 first:border-t-0 first:pt-0">
      <legend className="mb-2 text-sm font-semibold">{title}</legend>
      {children}
    </fieldset>
  );
}

function Chip({ active, onClick, children }: { active: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <button type="button" aria-pressed={active} onClick={onClick} className={`${chipBase} ${active ? chipOn : chipOff}`}>
      <span className="text-sm">{children}</span>
    </button>
  );
}

type PriceFieldsProps = {
  minPrice: string;
  maxPrice: string;
  onChange: (min: string, max: string) => void;
};

/** Hai ô giá: áp dụng sau khi dừng gõ 500 ms; các mốc nhanh áp dụng ngay. */
function PriceFields({ minPrice, maxPrice, onChange }: PriceFieldsProps) {
  const [min, setMin] = useState(minPrice);
  const [max, setMax] = useState(maxPrice);
  const [prevMin, setPrevMin] = useState(minPrice);
  const [prevMax, setPrevMax] = useState(maxPrice);

  // URL đổi từ bên ngoài (đặt lại, mốc nhanh, nút Back) thì đồng bộ lại ô nhập.
  if (prevMin !== minPrice) {
    setPrevMin(minPrice);
    setMin(minPrice);
  }
  if (prevMax !== maxPrice) {
    setPrevMax(maxPrice);
    setMax(maxPrice);
  }

  useEffect(() => {
    if (min === minPrice && max === maxPrice) return;
    const timer = window.setTimeout(() => onChange(min, max), 500);
    return () => window.clearTimeout(timer);
  }, [min, max, minPrice, maxPrice, onChange]);

  const digits = (value: string) => value.replace(/\D/g, '');
  const inputClass = 'h-11 w-full min-w-0 border border-neutral-300 bg-white px-3 text-sm';

  return (
    <div>
      <div className="flex items-center gap-2">
        <input
          inputMode="numeric"
          aria-label="Giá từ"
          placeholder="Từ"
          value={min}
          onChange={(event) => setMin(digits(event.target.value))}
          className={inputClass}
        />
        <span aria-hidden className="text-neutral-400">–</span>
        <input
          inputMode="numeric"
          aria-label="Giá đến"
          placeholder="Đến"
          value={max}
          onChange={(event) => setMax(digits(event.target.value))}
          className={inputClass}
        />
      </div>
      <div className="mt-2 flex flex-wrap gap-2">
        {PRICE_PRESETS.map((preset) => (
          <Chip
            key={preset.label}
            active={minPrice === preset.min && maxPrice === preset.max}
            onClick={() => onChange(preset.min, preset.max)}
          >
            {preset.label}
          </Chip>
        ))}
      </div>
    </div>
  );
}

type FilterFieldsProps = {
  filters: ProductFilters;
  tags: Tag[];
  /** Size và màu có thật từ backend; chưa có (hoặc lỗi) thì dùng danh sách dự phòng trong code. */
  options: FilterOptions | null;
  onChange: (changes: Partial<ProductFilters>) => void;
};

/** Các nhóm lọc dùng chung cho cột bên trái (desktop) và ngăn kéo (mobile). */
export function FilterFields({ filters, tags, options, onChange }: FilterFieldsProps) {
  const sizeGroups = options ? groupSizes(options.sizes) : SIZE_GROUPS;
  const colors = options
    ? options.colors.map((name) => ({ name, hex: swatchFor(name) }))
    : COLORS;

  return (
    <div>
      {sizeGroups.length > 0 && (
      <FilterSection title="Kích cỡ">
        <div className="space-y-2">
          {sizeGroups.map((group) => (
            <div key={group.label} className="flex flex-wrap items-center gap-2">
              <span className="w-12 text-xs text-neutral-500">{group.label}</span>
              {group.sizes.map((size) => (
                <Chip
                  key={size}
                  active={filters.size.toLowerCase() === size.toLowerCase()}
                  onClick={() => onChange({ size: filters.size.toLowerCase() === size.toLowerCase() ? '' : size })}
                >
                  {size}
                </Chip>
              ))}
            </div>
          ))}
        </div>
      </FilterSection>
      )}

      {colors.length > 0 && (
      <FilterSection title="Màu sắc">
        <div className="flex flex-wrap gap-2">
          {colors.map((color) => {
            const active = filters.color.toLowerCase() === color.name.toLowerCase();
            return (
              <button
                key={color.name}
                type="button"
                aria-pressed={active}
                onClick={() => onChange({ color: active ? '' : color.name })}
                className={`${chipBase} ${active ? chipOn : chipOff}`}
              >
                <span aria-hidden className="h-4 w-4 rounded-full border border-neutral-400" style={{ background: color.hex }} />
                <span className="text-sm">{color.name}</span>
              </button>
            );
          })}
        </div>
      </FilterSection>
      )}

      <FilterSection title="Khoảng giá">
        <PriceFields
          minPrice={filters.minPrice}
          maxPrice={filters.maxPrice}
          onChange={(min, max) => onChange({ minPrice: min, maxPrice: max })}
        />
      </FilterSection>

      {tags.length > 0 && (
        <FilterSection title="Thẻ">
          <div className="flex flex-wrap gap-2">
            {tags.map((tag) => (
              <Chip
                key={tag.id}
                active={filters.tagId === String(tag.id)}
                onClick={() => onChange({ tagId: filters.tagId === String(tag.id) ? '' : String(tag.id) })}
              >
                {tag.name}
              </Chip>
            ))}
          </div>
        </FilterSection>
      )}

      <FilterSection title="Tình trạng">
        <label className="flex min-h-[44px] cursor-pointer items-center gap-3 text-sm">
          <input
            type="checkbox"
            checked={filters.inStock}
            onChange={(event) => onChange({ inStock: event.target.checked })}
            className="h-5 w-5 accent-[#e60012]"
          />
          Chỉ hiện sản phẩm còn hàng
        </label>
      </FilterSection>
    </div>
  );
}

