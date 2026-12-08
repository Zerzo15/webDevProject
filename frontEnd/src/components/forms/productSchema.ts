import { z } from 'zod';

import type { Product, ProductPayload } from '../../api/catalog';

const variantSchema = z.object({
  variantId: z.number().nullable(),
  size: z.string().trim().min(1, 'Bắt buộc').max(50, 'Tối đa 50 ký tự'),
  color: z.string().trim().min(1, 'Bắt buộc').max(50, 'Tối đa 50 ký tự'),
  stockQuantity: z.string().regex(/^\d{1,6}$/, 'Số nguyên không âm'),
});

export const productSchema = z.object({
  name: z.string().trim().min(1, 'Tên sản phẩm là bắt buộc').max(150, 'Tối đa 150 ký tự'),
  slug: z
    .string()
    .trim()
    .max(180, 'Tối đa 180 ký tự')
    .refine(
      (value) => value === '' || /^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(value),
      'Slug chỉ gồm chữ thường, số và dấu gạch ngang',
    ),
  description: z.string().max(5000, 'Tối đa 5000 ký tự'),
  brand: z.string().max(100, 'Tối đa 100 ký tự'),
  material: z.string().max(100, 'Tối đa 100 ký tự'),
  basePrice: z
    .string()
    .regex(/^\d+(\.\d{1,2})?$/, 'Giá phải là số không âm, tối đa 2 chữ số thập phân'),
  weightGrams: z.string().regex(/^\d{1,6}$/, 'Khối lượng phải là số nguyên không âm'),
  categoryId: z.string(),
  active: z.boolean(),
  tagIds: z.array(z.number()),
  variants: z.array(variantSchema).min(1, 'Cần ít nhất một biến thể'),
});

export type ProductFormValues = z.infer<typeof productSchema>;

export const emptyProductForm: ProductFormValues = {
  name: '',
  slug: '',
  description: '',
  brand: '',
  material: '',
  basePrice: '0',
  weightGrams: '0',
  categoryId: '',
  active: true,
  tagIds: [],
  variants: [{ variantId: null, size: '', color: '', stockQuantity: '0' }],
};

export function toProductFormValues(product: Product): ProductFormValues {
  return {
    name: product.name,
    slug: product.slug,
    description: product.description ?? '',
    brand: product.brand ?? '',
    material: product.material ?? '',
    basePrice: String(product.basePrice),
    weightGrams: String(product.weightGrams),
    categoryId: product.categoryId != null ? String(product.categoryId) : '',
    active: product.active,
    tagIds: product.tags.map((tag) => tag.id),
    variants: product.variants.map((variant) => ({
      variantId: variant.id,
      size: variant.size ?? '',
      color: variant.color ?? '',
      stockQuantity: String(variant.stockQuantity),
    })),
  };
}

export function toProductPayload(values: ProductFormValues): ProductPayload {
  return {
    name: values.name.trim(),
    slug: values.slug.trim() === '' ? null : values.slug.trim(),
    description: values.description.trim() === '' ? null : values.description.trim(),
    brand: values.brand.trim() === '' ? null : values.brand.trim(),
    material: values.material.trim() === '' ? null : values.material.trim(),
    basePrice: Number(values.basePrice),
    weightGrams: Number(values.weightGrams),
    categoryId: values.categoryId === '' ? null : Number(values.categoryId),
    active: values.active,
    tagIds: values.tagIds,
    variants: values.variants.map((variant) => ({
      id: variant.variantId,
      size: variant.size.trim(),
      color: variant.color.trim(),
      stockQuantity: Number(variant.stockQuantity),
    })),
  };
}
