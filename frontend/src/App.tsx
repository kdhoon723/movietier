//20241476-김도훈-(2026-12-05)
// 라우트 목록(design.md 6.6)
import { Navigate, Route, Routes } from 'react-router';
import Layout from './components/Layout';
import RequireAuth from './components/RequireAuth';
import HomePage from './pages/HomePage';
import ExplorePage from './pages/ExplorePage';
import LoginPage from './pages/LoginPage';
import MovieDetailPage from './pages/MovieDetailPage';
import MePage from './pages/MePage';
import NotFoundPage from './pages/NotFoundPage';
import OnboardingPage from './pages/OnboardingPage';
import RecommendPage from './pages/RecommendPage';
import SignupPage from './pages/SignupPage';
import UsersPage from './pages/UsersPage';
import UserTiersPage from './pages/UserTiersPage';

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="login" element={<LoginPage />} />
        <Route path="signup" element={<SignupPage />} />
        <Route path="explore" element={<ExplorePage />} />
        <Route path="movies/:id" element={<MovieDetailPage />} />
        <Route path="onboarding" element={<RequireAuth><OnboardingPage /></RequireAuth>} />
        <Route path="recommend" element={<RequireAuth><RecommendPage /></RequireAuth>} />
        <Route path="me" element={<RequireAuth><MePage /></RequireAuth>} />
        <Route path="me/tiers" element={<Navigate to="/me" replace />} />
        <Route path="me/taste" element={<Navigate to="/me?tab=taste" replace />} />
        <Route path="users" element={<UsersPage />} />
        <Route path="u/:username" element={<UserTiersPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
