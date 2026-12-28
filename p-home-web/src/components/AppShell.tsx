"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { ReactNode, useEffect, useState } from "react";

const nav = [
  ["داشبورد", "/", "⌂"],
  ["مشتریان (Tenant)", "/tenants", "♙"],
  ["ساختمان‌ها", "/buildings", "▦"],
  ["کاربران و دسترسی", "/identity", "♟"],
  ["اشتراک‌ها", "/subscriptions", "◇"],
  ["Audit و امنیت", "/audit", "✓"],
];

export default function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const [authenticated, setAuthenticated] = useState<boolean | null>(null);

  useEffect(() => {
    const signedIn = localStorage.getItem("phome-session") === "active";
    setAuthenticated(signedIn);
    if (!signedIn && pathname !== "/login") router.replace("/login");
  }, [pathname, router]);

  if (pathname === "/login") return <>{children}</>;
  if (authenticated === null) return <div className="app-loading">در حال بارگذاری پنل…</div>;
  if (!authenticated) return null;

  return (
    <>
      <aside className="sidebar">
        <div className="brand"><div className="brand-mark">P</div><div><b>P-Home</b><small>پنل مدیر پلتفرم</small></div></div>
        <nav>
          {nav.map(([label, href, icon]) => (
            <Link href={href} key={href} className={pathname === href ? "active" : ""}><span>{icon}</span>{label}</Link>
          ))}
        </nav>
        <div className="sidebar-foot"><span>●</span><div><b>همه سرویس‌ها فعال</b><small>آخرین بررسی چند لحظه پیش</small></div></div>
      </aside>
      <div className="content">{children}</div>
    </>
  );
}
