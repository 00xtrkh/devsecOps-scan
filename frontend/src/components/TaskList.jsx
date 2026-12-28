import React from 'react';

export default function TaskList({
  tasks, isAdmin, users, edit, search, onEdit, onSave, onDelete, onAssign,
  onSearchChange, onSearch, onClear, onRefresh
}) {
  return <section className="panel task-panel">
    <div className="section-heading"><h2>Tâches ({tasks.length})</h2>
      <button className="secondary" onClick={onRefresh}>Actualiser</button>
    </div>
    <form className="search-row" onSubmit={onSearch}>
      <input aria-label="Rechercher une tâche" placeholder="Rechercher un titre" value={search}
        onChange={event => onSearchChange(event.target.value)} />
      <button type="submit">Rechercher</button>
      <button className="secondary" type="button" onClick={onClear}>Effacer</button>
    </form>
    {tasks.length === 0 && <p className="empty">Aucune tâche à afficher.</p>}
    <ul className="task-list">{tasks.map(task => <li key={task.id}>
      {edit?.id === task.id ? <div className="edit-form">
        <input aria-label="Titre modifié" value={edit.title || ''}
          onChange={event => onEdit({ ...edit, title: event.target.value })} />
        <textarea aria-label="Description modifiée" value={edit.description || ''}
          onChange={event => onEdit({ ...edit, description: event.target.value })} />
        <select aria-label="Statut modifié" value={edit.status || 'TODO'}
          onChange={event => onEdit({ ...edit, status: event.target.value })}>
          <option value="TODO">À faire</option><option value="IN_PROGRESS">En cours</option>
          <option value="DONE">Terminé</option>
        </select>
        <div className="actions"><button onClick={() => onSave(edit)}>Enregistrer</button>
          <button className="secondary" onClick={() => onEdit(null)}>Annuler</button></div>
      </div> : <>
        <div className="section-heading"><strong>{task.title || '(Sans titre)'}</strong>
          <span className="status">{task.status || 'Aucun statut'}</span></div>
        {isAdmin && <label className="assignee-label">Attribuée à
          <select aria-label={`Responsable de ${task.title || 'la tâche'}`}
            value={task.ownerUsername || ''}
            onChange={event => onAssign(task.id, event.target.value)}>
            {users.map(user => <option key={user.id} value={user.username}>{user.username}</option>)}
          </select>
        </label>}
        {/* VULN-13 : description HTML non filtrée (XSS stockée). */}
        <div className="description" dangerouslySetInnerHTML={{ __html: task.description || '' }} />
        <div className="actions"><button className="secondary" onClick={() => onEdit({ ...task })}>Modifier</button>
          <button className="danger" onClick={() => onDelete(task.id)}>Supprimer</button></div>
      </>}
    </li>)}</ul>
  </section>;
}
