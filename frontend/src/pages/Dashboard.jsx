import { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../services/api';
import AuthService from '../services/auth.service';
import EmployeeAdmin from '../components/EmployeeAdmin';

// Shown after login. Calls GET /api/employees/me with the JWT
// (api.js adds the "Authorization: Bearer <token>" header).
function Dashboard() {
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState('');

  const logout = () => {
    AuthService.logout();
    window.location.href = '/login';
  };

  useEffect(() => {
    api.get('/employees/me')
      .then((response) => setProfile(response.data))
      .catch((err) => {
        if (err.response?.status === 401) {
          // token missing, expired or invalid -> back to login
          logout();
          return;
        }
        setError(getErrorMessage(err, 'Could not load your profile'));
      });
  }, []);

  return (
    <div className="container">
      <div className="card">
        <h2>Dashboard</h2>
        <p>Welcome to Pravah HRMS!</p>

        {error && <div style={{ color: '#ef4444', marginTop: '1rem' }}>{error}</div>}

        {profile && (
          <div style={{ marginTop: '1rem', textAlign: 'left' }}>
            <p><strong>Name:</strong> {profile.firstName} {profile.lastName}</p>
            <p><strong>Employee code:</strong> {profile.employeeCode}</p>
            <p><strong>Email:</strong> {profile.email}</p>
            <p><strong>Role:</strong> {profile.role}</p>
          </div>
        )}

        {profile && (profile.role === 'ROLE_HR' || profile.role === 'ROLE_ADMIN') && (
          <EmployeeAdmin isAdmin={profile.role === 'ROLE_ADMIN'} />
        )}

        <button onClick={logout} style={{ background: '#ef4444', marginTop: '1rem' }}>Logout</button>
      </div>
    </div>
  );
}

export default Dashboard;
