//20241476-김도훈-(2026-12-05)
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router';
import 'pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css';
import './styles/theme.scss';
import App from './App';
import { AuthProvider } from './components/AuthContext';
import { ToastProvider } from './components/Toast';

const root = document.getElementById('root');
if (!root) {
  throw new Error('#root 요소가 없어요');
}

createRoot(root).render(
  <StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <ToastProvider>
          <App />
        </ToastProvider>
      </AuthProvider>
    </BrowserRouter>
  </StrictMode>,
);
