import { z } from 'zod';

import type { Category, CategoryPayload } from '../../api/catalog';

export const categorySchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, 'Tên danh mục là bắt buộc')
    .max(100, 'Tối đa 100 ký tự'),
  slug: z
    .string()
    .trim()
    .max(120, 'Tối đa 120 ký tự')
    .refine(
      (value) => value === '' || /^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(value),
      'Slug chỉ gồm chữ thường, số và dấu gạch ngang',
    ),
  description: z.string().max(2000, 'Tối đa 2000 ký tự'),
  parentId: z.string(),
  displayOrder: z
    .string()
    .regex(/^\d{1,6}$/, 'Thứ tự phải là số nguyên không âm'),
  active: z.boolean(),
});

export type CategoryFormValues = z.infer<typeof categorySchema>;

export const emptyCategoryForm: CategoryFormValues = {
  name: '',
  slug: '',
  description: '',
  parentId: '',
  displayOrder: '0',
  active: true,
};

export function toCategoryFormValues(category: Category): CategoryFormValues {
  return {
    name: category.name,
    slug: category.slug,
    description: category.description ?? '',
    parentId: category.parentId != null ? String(category.parentId) : '',
    displayOrder: String(category.displayOrder),
    active: category.active,
  };
}

export function toCategoryPayload(values: CategoryFormValues): CategoryPayload {
  return {
    name: values.name.trim(),
    slug: values.slug.trim() === '' ? null : values.slug.trim(),
    description: values.description.trim() === '' ? null : values.description.trim(),
    parentId: values.parentId === '' ? null : Number(values.parentId),
    displayOrder: Number(values.displayOrder),
    active: values.active,
  };
}
