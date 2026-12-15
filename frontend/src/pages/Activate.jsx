import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import AuthService from '../services/auth.service';
import { getErrorMessage } from '../services/api';

function Activate() {
    const [step, setStep] = useState(1); // 1: Send OTP, 2: Verify & Signup
    const [email, setEmail] = useState('');
    const [otp, setOtp] = useState('');
    const [password, setPassword] = useState('');
    const [message, setMessage] = useState('');
    const navigate = useNavigate();

    const handleSendOtp = async (e) => {
        e.preventDefault();
        try {
            await AuthService.sendOtp(email);
            setStep(2);
            setMessage('OTP sent! Check the Backend Console logs.');
        } catch (err) {
            setMessage('Error: ' + getErrorMessage(err, 'Failed to send OTP'));
        }
    };

    const handleSignup = async (e) => {
        e.preventDefault();
        try {
            await AuthService.signup(email, otp, password);
            // Success
            alert('Account Activated! Please Login.');
            navigate('/login');
        } catch (err) {
            setMessage('Error: ' + getErrorMessage(err, 'Activation Failed'));
        }
    };

    return (
        <div className="container">
            <div className="card">
                <h2>Activate Account</h2>
                <p style={{ color: '#94a3b8', marginBottom: '2rem' }}>
                    {step === 1 ? 'Enter your employee email' : 'Verify OTP and Set Password'}
                </p>

                {message && <div style={{ color: '#a855f7', marginBottom: '1rem' }}>{message}</div>}

                {step === 1 ? (
                    <form onSubmit={handleSendOtp}>
                        <div className="input-group">
                            <label>Employee Email</label>
                            <input
                                type="email"
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                                placeholder="e.g. pavan@example.com"
                                required
                            />
                        </div>
                        <button type="submit">Send OTP</button>
                    </form>
                ) : (
                    <form onSubmit={handleSignup}>
                        <div className="input-group">
                            <label>Enter OTP</label>
                            <input
                                type="text"
                                value={otp}
                                onChange={(e) => setOtp(e.target.value)}
                                placeholder="6-digit code"
                                required
                            />
                        </div>
                        <div className="input-group">
                            <label>Set Password</label>
                            <input
                                type="password"
                                value={password}
                                onChange={(e) => setPassword(e.target.value)}
                                required
                            />
                        </div>
                        <button type="submit">Activate & Signup</button>
                    </form>
                )}

                <div className="link">
                    <Link to="/login">Back to Login</Link>
                </div>
            </div>
        </div>
    );
}

export default Activate;
