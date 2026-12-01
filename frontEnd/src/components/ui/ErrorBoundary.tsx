import React from 'react';
import { Button } from './Button';

interface State { hasError: boolean; }

export class ErrorBoundary extends React.Component<{ children: React.ReactNode }, State> {
  state: State = { hasError: false };

  static getDerivedStateFromError(): State {
    return { hasError: true };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen flex flex-col items-center justify-center p-6 text-center gap-4">
          <h1 className="text-2xl font-bold">Đã xảy ra lỗi hiển thị</h1>
          <p className="text-sm text-neutral-500 max-w-md">Vui lòng thử tải lại trang hoặc quay về trang chủ.</p>
          <div className="flex gap-3">
            <Button onClick={() => this.setState({ hasError: false })}>Thử lại</Button>
            <Button variant="secondary" onClick={() => { window.location.href = '/'; }}>Về trang chủ</Button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}