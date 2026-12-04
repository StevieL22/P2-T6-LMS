import type { Metadata } from "next";
import "./index.css";

export const metadata: Metadata = {
  title: "Ultimate Training Courses",
  description: "Explore training courses and select the ones you want to take.",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
