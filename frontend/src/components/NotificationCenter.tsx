import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  getNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  type UserNotification,
} from "../api/notifications";
import type { ProfileRole } from "../api/profile";

type NotificationCenterProps = {
  role: ProfileRole;
};

function describeError(error: unknown): string {
  if (error instanceof TypeError) {
    return "Could not reach the notification service. Check that the backend is running.";
  }
  return error instanceof Error ? error.message : "Notifications could not be loaded.";
}

function NotificationCenter({ role }: NotificationCenterProps) {
  const navigate = useNavigate();
  const [notifications, setNotifications] = useState<UserNotification[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [isOpen, setIsOpen] = useState(false);
  const [isUpdating, setIsUpdating] = useState(false);
  const [error, setError] = useState("");

  const refresh = useCallback(async () => {
    try {
      const result = await getNotifications();
      setNotifications(result.notifications);
      setUnreadCount(result.unreadCount);
      setError("");
    } catch (loadError) {
      setError(describeError(loadError));
    }
  }, []);

  useEffect(() => {
    void refresh();
    const intervalId = window.setInterval(() => void refresh(), 15_000);
    return () => window.clearInterval(intervalId);
  }, [refresh]);

  async function handleNotificationClick(notification: UserNotification) {
    setError("");
    setIsUpdating(true);
    try {
      if (notification.readAt === null) {
        await markNotificationRead(notification.id);
      }
      setIsOpen(false);
      navigate(
        role === "CUSTOMER"
          ? "/customer/payment-requests"
          : "/business-owner/payment-requests#sent-requests",
      );
      await refresh();
    } catch (actionError) {
      setError(describeError(actionError));
    } finally {
      setIsUpdating(false);
    }
  }

  async function handleMarkAllRead() {
    setError("");
    setIsUpdating(true);
    try {
      await markAllNotificationsRead();
      await refresh();
    } catch (actionError) {
      setError(describeError(actionError));
    } finally {
      setIsUpdating(false);
    }
  }

  return (
    <div className="notification-center">
      <button
        aria-controls="notifications-panel"
        aria-expanded={isOpen}
        aria-label={`Notifications${unreadCount > 0 ? `, ${unreadCount} unread` : ""}`}
        className="notification-trigger"
        onClick={() => setIsOpen((open) => !open)}
        type="button"
      >
        <svg aria-hidden="true" viewBox="0 0 24 24">
          <path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4" />
        </svg>
        <span>Notifications</span>
        {unreadCount > 0 && (
          <span aria-hidden="true" className="notification-count">
            {unreadCount > 99 ? "99+" : unreadCount}
          </span>
        )}
      </button>
      {isOpen && (
        <section
          aria-label="Notifications"
          className="notification-panel"
          id="notifications-panel"
        >
          <div className="notification-panel-heading">
            <h2>Notifications</h2>
            {unreadCount > 0 && (
              <button
                className="notification-mark-all"
                disabled={isUpdating}
                onClick={() => void handleMarkAllRead()}
                type="button"
              >
                Mark all read
              </button>
            )}
          </div>
          {error && <p className="notification-error" role="alert">{error}</p>}
          {notifications.length === 0 ? (
            <p className="notification-empty">No notifications yet.</p>
          ) : (
            <ul className="notification-list">
              {notifications.map((notification) => (
                <li key={notification.id}>
                  <button
                    aria-label={`${notification.title}${notification.readAt === null ? ", unread" : ""}: ${notification.message}`}
                    className={`notification-item${notification.readAt === null ? " notification-item-unread" : ""}`}
                    disabled={isUpdating}
                    onClick={() => void handleNotificationClick(notification)}
                    type="button"
                  >
                    <span className="notification-item-heading">
                      <strong>{notification.title}</strong>
                      {notification.readAt === null && (
                        <span className="notification-unread-dot" aria-label="Unread" />
                      )}
                    </span>
                    <span>{notification.message}</span>
                    <time dateTime={notification.createdAt}>
                      {new Date(notification.createdAt).toLocaleString()}
                    </time>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
    </div>
  );
}

export default NotificationCenter;
