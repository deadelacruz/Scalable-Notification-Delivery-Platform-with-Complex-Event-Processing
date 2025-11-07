// Notification Platform Frontend JavaScript
// Uses modern JavaScript features including arrow functions, async/await, and streams-like operations

const API_BASE_URL = '/api/notifications';

// DOM Elements
const notificationForm = document.getElementById('notificationForm');
const notificationsList = document.getElementById('notificationsList');
const totalNotifications = document.getElementById('totalNotifications');
const sentCount = document.getElementById('sentCount');
const queuedCount = document.getElementById('queuedCount');
const failedCount = document.getElementById('failedCount');

// State management
let notifications = [];
let statusCheckIntervals = new Map();

// Initialize
document.addEventListener('DOMContentLoaded', () => {
    notificationForm.addEventListener('submit', handleSubmit);
    loadNotifications();
});

// Handle form submission using async/await
async function handleSubmit(event) {
    event.preventDefault();
    
    const formData = {
        userId: document.getElementById('userId').value,
        country: document.getElementById('country').value,
        channel: document.getElementById('channel').value,
        message: document.getElementById('message').value,
        scheduleAt: getScheduleAt()
    };
    
    try {
        const response = await sendNotification(formData);
        showSuccess('Notification created successfully!');
        addNotificationToList(response);
        startStatusPolling(response.id);
        notificationForm.reset();
    } catch (error) {
        showError('Failed to send notification: ' + error.message);
    }
}

// Send notification using fetch API
async function sendNotification(data) {
    const response = await fetch(API_BASE_URL, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        },
        body: JSON.stringify(data)
    });
    
    if (!response.ok) {
        const error = await response.json();
        throw new Error(error.message || 'Failed to send notification');
    }
    
    return await response.json();
}

// Get status using async/await
async function getStatus(notificationId) {
    const response = await fetch(`${API_BASE_URL}/${notificationId}/status`);
    if (!response.ok) {
        throw new Error('Failed to get status');
    }
    return await response.json();
}

// Start polling for status updates
function startStatusPolling(notificationId) {
    // Clear existing interval if any
    if (statusCheckIntervals.has(notificationId)) {
        clearInterval(statusCheckIntervals.get(notificationId));
    }
    
    const interval = setInterval(async () => {
        try {
            const status = await getStatus(notificationId);
            updateNotificationStatus(notificationId, status);
            
            // Stop polling if notification is in final state
            if (['SENT', 'FAILED', 'DROPPED'].includes(status.status)) {
                clearInterval(interval);
                statusCheckIntervals.delete(notificationId);
            }
        } catch (error) {
            console.error('Error polling status:', error);
            clearInterval(interval);
            statusCheckIntervals.delete(notificationId);
        }
    }, 2000); // Poll every 2 seconds
    
    statusCheckIntervals.set(notificationId, interval);
}

// Update notification status in the UI
function updateNotificationStatus(notificationId, statusData) {
    const notification = notifications.find(n => n.id === notificationId);
    if (notification) {
        notification.status = statusData.status;
        notification.retryCount = statusData.retryCount;
        notification.failureReason = statusData.failureReason;
        renderNotifications();
        updateStats();
    }
}

// Add notification to the list
function addNotificationToList(notification) {
    notifications.unshift(notification); // Add to beginning
    if (notifications.length > 20) {
        notifications = notifications.slice(0, 20); // Keep only last 20
    }
    renderNotifications();
    updateStats();
    startStatusPolling(notification.id);
}

// Render notifications using functional programming (map, filter)
function renderNotifications() {
    if (notifications.length === 0) {
        notificationsList.innerHTML = '<p class="text-muted">No notifications yet. Send one to get started!</p>';
        return;
    }
    
    // Use map to transform notifications to HTML
    const html = notifications
        .map(notification => createNotificationCard(notification))
        .join('');
    
    notificationsList.innerHTML = html;
}

// Create notification card HTML
function createNotificationCard(notification) {
    const statusClass = `status-${notification.status.toLowerCase()}`;
    const scheduleInfo = notification.scheduleAt ? 
        `<small class="text-muted"><i class="fas fa-clock"></i> Scheduled: ${formatDateTime(notification.scheduleAt)}</small>` : 
        '';
    
    return `
        <div class="card notification-card">
            <div class="card-body">
                <div class="d-flex justify-content-between align-items-start">
                    <div>
                        <h5 class="card-title">
                            <span class="status-badge ${statusClass}">${notification.status}</span>
                            <span class="ms-2">${notification.channel}</span>
                        </h5>
                        <p class="card-text"><strong>User:</strong> ${notification.userId}</p>
                        <p class="card-text"><strong>Country:</strong> ${notification.country}</p>
                        <p class="card-text">${notification.message}</p>
                        ${scheduleInfo}
                        ${notification.failureReason ? `<p class="text-danger mt-2"><small>Error: ${notification.failureReason}</small></p>` : ''}
                        ${notification.retryCount > 0 ? `<p class="text-info mt-2"><small>Retry count: ${notification.retryCount}</small></p>` : ''}
                    </div>
                    <div class="text-end">
                        <small class="text-muted">${formatDateTime(notification.createdAt)}</small>
                    </div>
                </div>
            </div>
        </div>
    `;
}

// Update statistics using reduce
function updateStats() {
    const stats = notifications.reduce((acc, n) => {
        acc.total++;
        acc[n.status.toLowerCase()] = (acc[n.status.toLowerCase()] || 0) + 1;
        return acc;
    }, { total: 0, sent: 0, queued: 0, failed: 0, retrying: 0, dropped: 0, delayed: 0 });
    
    totalNotifications.textContent = stats.total;
    sentCount.textContent = stats.sent || 0;
    queuedCount.textContent = (stats.queued || 0) + (stats.processing || 0);
    failedCount.textContent = stats.failed || 0;
}

// Helper function to get schedule date
function getScheduleAt() {
    const scheduleInput = document.getElementById('scheduleAt').value;
    if (!scheduleInput) return null;
    
    // Convert local datetime to ISO string
    const date = new Date(scheduleInput);
    return date.toISOString();
}

// Format date time
function formatDateTime(dateString) {
    if (!dateString) return '';
    const date = new Date(dateString);
    return date.toLocaleString();
}

// Show success message
function showSuccess(message) {
    showAlert(message, 'success');
}

// Show error message
function showError(message) {
    showAlert(message, 'danger');
}

// Show alert
function showAlert(message, type) {
    const alertDiv = document.createElement('div');
    alertDiv.className = `alert alert-${type} alert-dismissible fade show`;
    alertDiv.innerHTML = `
        ${message}
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    `;
    
    const formSection = document.querySelector('.form-section');
    formSection.insertBefore(alertDiv, formSection.firstChild);
    
    setTimeout(() => {
        alertDiv.remove();
    }, 5000);
}

// Load notifications (placeholder for future implementation)
function loadNotifications() {
    // In a real application, this would fetch from an API
    notifications = [];
    renderNotifications();
    updateStats();
}

