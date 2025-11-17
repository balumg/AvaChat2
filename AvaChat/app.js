const form = document.getElementById('chat-form');
const input = document.getElementById('user-input');
const chatBox = document.getElementById('chat-box');
const toggleDark = document.getElementById('toggle-dark');

// Local backend URL
const backendURL = 'http://localhost:8080';

// Toggle dark mode
toggleDark.addEventListener('click', () => document.body.classList.toggle('dark-mode'));

// Handle form submit
form.addEventListener('submit', (e) => {
    e.preventDefault();
    const text = input.value.trim();
    if(!text) return;
    addMessage('user', text);
    input.value='';
    sendMessage(text);
});

// Add message to chat box
function addMessage(sender, text){
    const div = document.createElement('div');
    div.className = 'chat-message ' + sender;
    div.textContent = text;
    chatBox.appendChild(div);
    chatBox.scrollTop = chatBox.scrollHeight;
}

// Send message to backend and handle streaming
function sendMessage(message){
    const url = backendURL + '/ava-stream?query=' + encodeURIComponent(message);
    const eventSource = new EventSource(url);
    let fullResponse = '';
    
    eventSource.onmessage = (event) => {
        if(event.data === '[DONE]'){
            addMessage('ava', fullResponse);
            eventSource.close();
        } else if(event.data.startsWith('[ERROR]')){
            addMessage('ava', event.data);
            eventSource.close();
        } else {
            fullResponse += event.data;
        }
    };

    eventSource.onerror = () => {
        addMessage('ava','[ERROR] Could not connect to Ava.');
        eventSource.close();
    };
}
