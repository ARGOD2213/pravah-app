import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import AuthService from '../services/auth.service';
import { getErrorMessage } from '../services/api';

function Login() {
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [error, setError] = useState('');
    const navigate = useNavigate();

    const handleLogin = async (e) => {
        e.preventDefault();
        try {
            await AuthService.login(email, password);
            navigate('/dashboard');
        } catch (err) {
            setError(getErrorMessage(err, 'Invalid credentials'));
        }
    };

    return (
        <div className="container">
            <div className="card">
                <h2>Welcome Back</h2>
                <p style={{ color: '#94a3b8', marginBottom: '2rem' }}>Login to access Pravah HRMS</p>

                {error && <div style={{ color: '#ef4444', marginBottom: '1rem' }}>{error}</div>}

                <form onSubmit={handleLogin}>
                    <div className="input-group">
                        <label>Email Address</label>
                        <input
                            type="email"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            required
                        />
                    </div>
                    <div className="input-group">
                        <label>Password</label>
                        <input
                            type="password"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            required
                        />
                    </div>
                    <button type="submit">Sign In</button>
                </form>

                <div className="link">
                    First time here? <Link to="/activate">Activate Account</Link>
                </div>
            </div>
        </div>
    );
}

export default Login;
