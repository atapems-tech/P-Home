"use client";

import { useRouter } from "next/navigation";
import { FormEvent, useState } from "react";

export default function LoginPage() {
  const router = useRouter();
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setLoading(true);
    setError("");
    const data = new FormData(event.currentTarget);
    if (!data.get("email") || !data.get("password")) {
      setError("ایمیل و رمز عبور الزامی هستند.");
      setLoading(false);
      return;
    }
    localStorage.setItem("phome-session", "active");
    setTimeout(() => router.replace("/"), 300);
  }

  return (
    <main className="login-page">
      <section className="login-card">
        <div className="brand-mark login-mark">P</div>
        <h1>P-Home</h1>
        <p>ورود به پنل مدیر پلتفرم</p>
        <form onSubmit={submit}>
          <label>ایمیل<input name="email" type="email" defaultValue="admin@phome.local" /></label>
          <label>رمز عبور<input name="password" type="password" defaultValue="demo-password" /></label>
          {error && <div className="form-error">{error}</div>}
          <button className="primary-btn login-btn" disabled={loading}>{loading ? "در حال ورود…" : "ورود امن"}</button>
        </form>
        <small>نسخه نمایشی Frontend — احراز هویت Backend در محیط production جایگزین شود.</small>
      </section>
    </main>
  );
}
