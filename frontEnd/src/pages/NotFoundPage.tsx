import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <main className="mx-auto max-w-3xl px-4 py-12">
      <h1 className="text-2xl font-bold">Không tìm thấy trang</h1>
      <p className="mt-2 text-neutral-600">Trang bạn tìm không tồn tại hoặc đã được chuyển đi.</p>
      <Link to="/" className="mt-4 inline-block font-semibold text-[#e60012] hover:underline">
        Về trang chủ
      </Link>
    </main>
  );
}
