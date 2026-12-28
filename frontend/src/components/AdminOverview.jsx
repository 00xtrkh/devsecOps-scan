import React from 'react';

export default function AdminOverview({ overview }) {
  if (!overview) return null;
  const metrics = [
    ['Utilisateurs', overview.users],
    ['Toutes les tâches', overview.tasks],
    ['À faire', overview.todo],
    ['En cours', overview.inProgress],
    ['Terminées', overview.done]
  ];

  return <section className="overview" aria-label="Statistiques administrateur">
    {metrics.map(([label, value]) => <div className="metric" key={label}>
      <span className="muted">{label}</span>
      <strong>{value}</strong>
    </div>)}
  </section>;
}
