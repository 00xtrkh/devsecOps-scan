import React from 'react';

export default function TaskForm({
  draft, isAdmin, users, assignee, onAssigneeChange, onChange, onSubmit
}) {
  return <section className="panel">
    <h2>Nouvelle tâche</h2>
    <form onSubmit={onSubmit}>
      <label>Titre
        <input value={draft.title} onChange={event => onChange({ ...draft, title: event.target.value })} />
      </label>
      <label>Description
        <textarea rows="4" value={draft.description}
          onChange={event => onChange({ ...draft, description: event.target.value })} />
      </label>
      {isAdmin && <label>Attribuer à
        <select value={assignee} onChange={event => onAssigneeChange(event.target.value)}>
          {users.map(user => <option key={user.id} value={user.username}>{user.username}</option>)}
        </select>
      </label>}
      <button type="submit">Ajouter la tâche</button>
    </form>
    <p className="muted small">L’absence de validation des tâches est volontaire dans ce labo.</p>
  </section>;
}
