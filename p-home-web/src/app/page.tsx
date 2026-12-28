import Link from "next/link";

const stats = [
  { label: "مشتریان فعال", value: "۱۲۸", change: "+۸٪ این ماه", tone: "blue" },
  { label: "ساختمان‌ها", value: "۳٬۴۲۶", change: "+۱۲۴ این ماه", tone: "green" },
  { label: "کاربران", value: "۱۸٬۹۴۲", change: "+۵٬۲٪ این ماه", tone: "purple" },
  { label: "هشدارهای فعال", value: "۳", change: "نیازمند بررسی", tone: "orange" },
];

const tenants = [
  ["مجتمع نگین", "۲۴۳ واحد", "۱۲ ساختمان", "فعال", "۱۴۰۴/۱۰/۲۸"],
  ["مدیریت آسمان", "۱۸۰ واحد", "۷ ساختمان", "فعال", "۱۴۰۴/۱۰/۲۵"],
  ["پروژه سپهر", "۹۶ واحد", "۴ ساختمان", "در انتظار", "۱۴۰۴/۱۰/۲۱"],
];

export default function Home() {
  return (
    <main>
      <header className="topbar">
        <div>
          <p className="eyebrow">داشبورد مدیریتی</p>
          <h1>نمای کلی سامانه</h1>
        </div>
        <div className="top-actions">
          <button className="icon-button" aria-label="اعلان‌ها">🔔</button>
          <div className="profile"><span>ع</span><div><b>مدیر سیستم</b><small>Platform Admin</small></div></div>
        </div>
      </header>

      <section className="stats-grid">
        {stats.map((item) => (
          <article className="stat-card" key={item.label}>
            <div className={`stat-icon ${item.tone}`}>{item.label.slice(0, 1)}</div>
            <div><p>{item.label}</p><strong>{item.value}</strong><small>{item.change}</small></div>
          </article>
        ))}
      </section>

      <section className="grid-two">
        <article className="panel chart-panel">
          <div className="panel-heading"><div><h2>رشد مشتریان</h2><p>۶ ماه اخیر</p></div><select aria-label="بازه زمانی"><option>۶ ماه</option><option>یک سال</option></select></div>
          <div className="chart" aria-label="نمودار رشد مشتریان">
            {[48, 58, 54, 68, 76, 92].map((height, i) => <div className="bar-wrap" key={i}><div className="bar" style={{ height: `${height}%` }} /><span>{["مرداد","شهریور","مهر","آبان","آذر","دی"][i]}</span></div>)}
          </div>
        </article>
        <article className="panel status-panel">
          <div className="panel-heading"><div><h2>وضعیت سامانه</h2><p>سلامت سرویس‌ها</p></div><span className="healthy">● پایدار</span></div>
          {[
            ["API Backend", "99.99%", "online"],
            ["PostgreSQL", "۴۱ms", "online"],
            ["Firebase Bridge", "۹۹٫۹۴%", "online"],
            ["Object Storage", "۹۹٫۹۷%", "online"],
          ].map(([name, value, state]) => <div className="service-row" key={name}><span className={state}/><b>{name}</b><small>{value}</small></div>)}
        </article>
      </section>

      <section className="panel table-panel">
        <div className="panel-heading"><div><h2>آخرین مشتریان</h2><p>Tenantهای تازه ایجاد شده</p></div><Link className="text-link" href="/tenants">مشاهده همه</Link></div>
        <div className="table-wrap">
          <table><thead><tr><th>نام سازمان</th><th>واحدها</th><th>ساختمان‌ها</th><th>وضعیت</th><th>تاریخ عضویت</th></tr></thead><tbody>
            {tenants.map((row) => <tr key={row[0]}>{row.map((cell, i) => i === 3 ? <td key={i}><span className={`badge ${cell === "فعال" ? "active" : "pending"}`}>{cell}</span></td> : <td key={i}>{cell}</td>)}</tr>)}
          </tbody></table>
        </div>
      </section>
    </main>
  );
}
