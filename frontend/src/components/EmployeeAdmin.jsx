import { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../services/api';

const EMPTY_FORM = {
  firstName: '',
  lastName: '',
  email: '',
  employeeCode: '',
  joiningDate: '',
  role: 'EMPLOYEE',
};

// Shown on the dashboard only for HR and ADMIN users.
// Lists employees (GET /api/employees) and onboards new ones (POST /api/employees).
// The backend checks the role again; hiding this panel is only for convenience.
function EmployeeAdmin({ isAdmin }) {
  const [employees, setEmployees] = useState([]);
  const [form, setForm] = useState(EMPTY_FORM);
  const [message, setMessage] = useState('');

  const loadEmployees = () => {
    api.get('/employees')
      .then((response) => setEmployees(response.data))
      .catch((err) => setMessage(getErrorMessage(err, 'Could not load employees')));
  };

  useEffect(() => {
    loadEmployees();
  }, []);

  const updateField = (event) => {
    setForm({ ...form, [event.target.name]: event.target.value });
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    try {
      await api.post('/employees', form);
      setMessage('Employee added. They can now activate their account.');
      setForm(EMPTY_FORM);
      loadEmployees();
    } catch (err) {
      setMessage(getErrorMessage(err, 'Could not add employee'));
    }
  };

  return (
    <div style={{ marginTop: '2rem', textAlign: 'left' }}>
      <h3>Add employee</h3>
      {message && <div style={{ color: '#a855f7', marginBottom: '1rem' }}>{message}</div>}

      <form onSubmit={handleSubmit}>
        <div className="input-group">
          <label>First name</label>
          <input name="firstName" value={form.firstName} onChange={updateField} required />
        </div>
        <div className="input-group">
          <label>Last name</label>
          <input name="lastName" value={form.lastName} onChange={updateField} />
        </div>
        <div className="input-group">
          <label>Email</label>
          <input type="email" name="email" value={form.email} onChange={updateField} required />
        </div>
        <div className="input-group">
          <label>Employee code</label>
          <input name="employeeCode" value={form.employeeCode} onChange={updateField} required />
        </div>
        <div className="input-group">
          <label>Joining date</label>
          <input type="date" name="joiningDate" value={form.joiningDate} onChange={updateField} required />
        </div>
        <div className="input-group">
          <label>Role</label>
          <select name="role" value={form.role} onChange={updateField}>
            <option value="EMPLOYEE">Employee</option>
            <option value="HR">HR</option>
            {isAdmin && <option value="ADMIN">Admin</option>}
          </select>
        </div>
        <button type="submit">Add employee</button>
      </form>

      <h3 style={{ marginTop: '2rem' }}>Employees ({employees.length})</h3>
      <ul style={{ paddingLeft: '1rem' }}>
        {employees.map((employee) => (
          <li key={employee.empId}>
            {employee.employeeCode} - {employee.firstName} {employee.lastName} ({employee.email})
            {employee.active ? ' - active' : ' - not activated'}
          </li>
        ))}
      </ul>
    </div>
  );
}

export default EmployeeAdmin;
