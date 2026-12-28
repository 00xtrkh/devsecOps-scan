import React from 'react';

export default function UsersPanel({ users, onChangeRole }) {
  return <section className="panel users-panel">
    <h2>Utilisateurs ({users.length})</h2>
    <ul className="user-list">{users.map(user => <li key={user.id}>
      <span>{user.username}</span><span className="status">{user.role}</span>
      <button className="secondary" onClick={() => onChangeRole(user)}>
        {user.role === 'ADMIN' ? 'Rendre utilisateur' : 'Rendre admin'}
      </button>
    </li>)}</ul>
  </section>;
}
