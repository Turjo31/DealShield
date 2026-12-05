import { Navigate, Route, Routes } from "react-router-dom";
import {
  dashboardPath,
  RequireRole,
  PublicOnlyRoute,
} from "./components/RequireRole";
import BusinessOwnerDashboardPage from "./pages/BusinessOwnerDashboardPage";
import CustomerDashboardPage from "./pages/CustomerDashboardPage";
import LoginPage from "./pages/LoginPage";
import RegisterPage from "./pages/RegisterPage";
import AdminDashboardPage from "./pages/AdminDashboardPage";
import CustomerPaymentRequestsPage from "./pages/CustomerPaymentRequestsPage";
import CustomerTransactionsPage from "./pages/CustomerTransactionsPage";
import BusinessOwnerPaymentRequestsPage from "./pages/BusinessOwnerPaymentRequestsPage";
import { useAuth } from "./auth/AuthContext";
import LandingPage from "./pages/LandingPage";
import ProfileDashboard from "./components/ProfileDashboard";

function HomeRedirect() {
  const { session } = useAuth();
  return session ? (
    <Navigate to={dashboardPath(session.role)} replace />
  ) : (
    <LandingPage />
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
        path="/customer/payment-requests"
        element={
          <RequireRole role="CUSTOMER">
            <CustomerPaymentRequestsPage />
          </RequireRole>
        }
      />
      <Route
        path="/customer/transactions"
        element={
          <RequireRole role="CUSTOMER">
            <CustomerTransactionsPage />
          </RequireRole>
        }
      />
      <Route
        path="/customer/profile"
        element={
          <RequireRole role="CUSTOMER">
            <ProfileDashboard role="CUSTOMER" />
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
      <Route
        path="/business-owner/payment-requests"
        element={
          <RequireRole role="BUSINESS_OWNER">
            <BusinessOwnerPaymentRequestsPage />
          </RequireRole>
        }
      />
      <Route
        path="/business-owner/profile"
        element={
          <RequireRole role="BUSINESS_OWNER">
            <ProfileDashboard role="BUSINESS_OWNER" />
          </RequireRole>
        }
      />
      <Route
        path="/admin/*"
        element={
          <RequireRole role="ADMIN">
            <AdminDashboardPage />
          </RequireRole>
        }
      />
      <Route path="*" element={<HomeRedirect />} />
    </Routes>
  );
}

export default App;
