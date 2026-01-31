import api from './api';

const AuthService = {
    login: async (email, password) => {
        const response = await api.post('/auth/login', { email, password });
        if (response.data.jwt) {
            localStorage.setItem('token', response.data.jwt);
        }
        return response.data;
    },

    sendOtp: async (email) => {
        const response = await api.post('/activation/send-otp', { email });
        return response.data;
    },

    signup: async (email, otp, password) => {
        const response = await api.post('/activation/signup', { email, otp, password });
        return response.data;
    },

    logout: () => {
        localStorage.removeItem('token');
    },

    getCurrentUser: () => {
        return localStorage.getItem('token');
    }
};

export default AuthService;
