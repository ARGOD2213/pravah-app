import axios from 'axios';

const api = axios.create({
    baseURL: import.meta.env.VITE_API_URL,
    headers: {
        'Content-Type': 'application/json',
    },
});

// Add a request interceptor to attach the JWT token
api.interceptors.request.use(
    (config) => {
        const token = localStorage.getItem('token');
        if (token) {
            config.headers.Authorization = `Bearer ${token}`;
        }
        return config;
    },
    (error) => Promise.reject(error)
);

export default api;

// Turns an axios error into a message for the user.
// The backend sends errors as ProblemDetail JSON: { status, title, detail, errors }.
export function getErrorMessage(error, fallback) {
    const data = error.response?.data;
    if (data && typeof data === 'object' && data.detail) {
        return data.detail;
    }
    if (typeof data === 'string' && data.length > 0) {
        return data;
    }
    return fallback;
}
