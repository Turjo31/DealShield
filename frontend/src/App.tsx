import { Navigate, Route, Routes } from "react-router-dom";
import { RequireRole, PublicOnlyRoute } from "./components/RequireRole";
import BusinessOwnerDashboardPage from "./pages/BusinessOwnerDashboardPage";
import CustomerDashboardPage from "./pages/CustomerDashboardPage";
import LoginPage from "./pages/LoginPage";
import RegisterPage from "./pages/RegisterPage";
import { useAuth } from "./auth/AuthContext";

function HomeRedirect() {
  const { session } = useAuth();
  return (
    <Navigate
      to={
        session?.role === "BUSINESS_OWNER"
          ? "/business-owner/dashboard"
          : session
            ? "/customer/dashboard"
            : "/login"
      }
      replace
    />
  );
}

function App() {
  return (
    <Routes>
      <Route path="/" element={<HomeRedirect />} />
      <Route
        path="/login"
        element={
          <PublicOnlyRoute>
            <LoginPage />
          </PublicOnlyRoute>
        }
      />
      <Route
        path="/register"
        element={
          <PublicOnlyRoute>
            <RegisterPage />
          </PublicOnlyRoute>
        }
      />
      <Route
        path="/customer/dashboard"
        element={
          <RequireRole role="CUSTOMER">
            <CustomerDashboardPage />
          </RequireRole>
        }
      />
      <Route
        path="/business-owner/dashboard"
        element={
          <RequireRole role="BUSINESS_OWNER">
            <BusinessOwnerDashboardPage />
          </RequireRole>
        }
      />
      <Route path="*" element={<HomeRedirect />} />
    </Routes>
  );
}

export default App;
