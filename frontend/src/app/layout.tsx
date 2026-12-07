import type { Metadata } from "next";
import "./globals.css";
import "./courses.css";
import { AuthProvider } from "@/contexts/AuthContext";
import { SignedInNotifications } from "@/contexts/NotificationsContext";
import type React from "react";

export const metadata: Metadata = {
  title: "Team 6 LMS",
  description: "Learning Management System",
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="en">
      <body>
        <AuthProvider>
          <SignedInNotifications>{children}</SignedInNotifications>
        </AuthProvider>
      </body>
    </html>
  );
}