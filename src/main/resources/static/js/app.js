const API = '/api';

let stripe = null;
let elements = null;
let currentOrder = null;
let menuPrices = {};

// ---------- DOM references ----------
const orderForm = document.getElementById('order-form');
const menuContainer = document.getElementById('menu');
const orderTotal = document.getElementById('order-total');
const payButton = document.getElementById('pay-button');
const paymentForm = document.getElementById('payment-form');
const paymentElementContainer = document.getElementById('payment-element');
const submitPaymentButton = document.getElementById('submit-payment');
const verifyButton = document.getElementById('verify-button');
const refundButton = document.getElementById('refund-button');
const orderDetails = document.getElementById('order-details');
const apiResponse = document.getElementById('api-response');
const statusDot = document.getElementById('status-dot');
const statusText = document.getElementById('status-text');

// ---------- helpers ----------
function setStatus(message, type = 'neutral') {
    statusText.textContent = message;
    statusDot.className = `status-dot ${type}`;
}

function money(minorUnits) {
    return `$${(minorUnits / 100).toFixed(2)}`;
}

function statusType(status) {
    if (status === 'PAID' || status === 'REFUNDED') return 'success';
    if (status === 'FAILED') return 'error';
    return 'neutral';
}

async function api(path, options = {}) {
    const res = await fetch(API + path, {
        ...options,
        headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    });
    const body = await res.json().catch(() => ({}));
    apiResponse.textContent = JSON.stringify(body, null, 2);
    if (!res.ok) throw new Error(body.error || `Request failed (${res.status})`);
    return body;
}

function renderOrder(order) {
    currentOrder = order;
    orderDetails.textContent = JSON.stringify(order, null, 2);
    verifyButton.disabled = false;
    payButton.disabled = order.status === 'PAID';
    refundButton.disabled = order.status !== 'PAID';
}

function selectedItems() {
    return [...menuContainer.querySelectorAll('input:checked')].map((el) => el.value);
}

function updateTotal() {
    const total = selectedItems().reduce((sum, name) => sum + menuPrices[name], 0);
    orderTotal.textContent = money(total);
}

// ---------- 0. load menu + Stripe ----------
async function loadMenu() {
    menuPrices = await api('/menu');
    menuContainer.innerHTML = '';

    for (const [name, price] of Object.entries(menuPrices)) {
        const label = document.createElement('label');
        label.className = 'menu-item';

        const checkbox = document.createElement('input');
        checkbox.type = 'checkbox';
        checkbox.value = name;
        checkbox.addEventListener('change', updateTotal);

        const nameSpan = document.createElement('span');
        nameSpan.textContent = name;

        const priceSpan = document.createElement('span');
        priceSpan.className = 'price';
        priceSpan.textContent = money(price);

        label.append(checkbox, nameSpan, priceSpan);
        menuContainer.appendChild(label);
    }
}

async function init() {
    try {
        await loadMenu();
        const config = await api('/payments/config');
        if (!config.publishableKey) {
            setStatus('Set STRIPE_PUBLISHABLE_KEY and restart the app', 'error');
            return;
        }
        stripe = Stripe(config.publishableKey);
        setStatus('Ready');
    } catch (err) {
        setStatus(err.message, 'error');
    }
}

// ---------- 1. create order ----------
orderForm.addEventListener('submit', async (event) => {
    event.preventDefault();

    const items = selectedItems();
    if (items.length === 0) {
        setStatus('Select at least one item', 'error');
        return;
    }

    try {
        setStatus('Creating order...');
        paymentForm.hidden = true;
        elements = null;

        const order = await api('/orders', {
            method: 'POST',
            body: JSON.stringify({ items }),
        });
        renderOrder(order);
        setStatus(`Order created: ${money(order.amount)}`);
    } catch (err) {
        setStatus(err.message, 'error');
    }
});

// ---------- 2a. start payment (create PaymentIntent, mount card form) ----------
payButton.addEventListener('click', async () => {
    if (!currentOrder) return setStatus('Create an order first', 'error');
    if (!stripe) return setStatus('Stripe is not configured', 'error');

    try {
        setStatus('Preparing payment...');
        const { clientSecret } = await api(`/payments/${currentOrder.id}/intent`, { method: 'POST' });

        paymentElementContainer.innerHTML = '';   // remove a previously mounted form
        elements = stripe.elements({ clientSecret });
        elements.create('payment').mount(paymentElementContainer);

        paymentForm.hidden = false;
        submitPaymentButton.disabled = false;
        setStatus('Enter card details, then click Pay now');
    } catch (err) {
        setStatus(err.message, 'error');
    }
});

// ---------- 2b. confirm payment with Stripe ----------
paymentForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!elements) return;

    submitPaymentButton.disabled = true;
    setStatus('Processing payment...');

    try {
        const { error, paymentIntent } = await stripe.confirmPayment({
            elements,
            redirect: 'if_required',                          // stay on this page for cards
            confirmParams: { return_url: window.location.href },
        });

        if (error) {                                          // e.g. card declined
            setStatus(error.message, 'error');
            submitPaymentButton.disabled = false;
            return;
        }

        setStatus(
            `Stripe status: ${paymentIntent.status}`,
            paymentIntent.status === 'succeeded' ? 'success' : 'neutral'
        );

        if (paymentIntent.status === 'succeeded') {
            // The webhook is the source of truth. Sync is a fallback so the UI updates
            // even when the Stripe CLI is not running. Both paths are idempotent.
            await syncOrder();
            paymentForm.hidden = true;
        }
    } catch (err) {
        setStatus(err.message, 'error');
        submitPaymentButton.disabled = false;
    }
});

async function syncOrder() {
    const order = await api(`/payments/${currentOrder.id}/sync`, { method: 'POST' });
    renderOrder(order);
    setStatus(`Order status: ${order.status}`, statusType(order.status));
}

// ---------- 3. verify order status (reads the backend database) ----------
verifyButton.addEventListener('click', async () => {
    if (!currentOrder) return;
    try {
        const order = await api(`/orders/${currentOrder.id}`);
        renderOrder(order);
        setStatus(`Order status: ${order.status}`, statusType(order.status));
    } catch (err) {
        setStatus(err.message, 'error');
    }
});

// ---------- optional: refund ----------
refundButton.addEventListener('click', async () => {
    if (!currentOrder || !confirm('Refund this order?')) return;
    try {
        const order = await api(`/payments/${currentOrder.id}/refund`, { method: 'POST' });
        renderOrder(order);
        setStatus('Refund issued', 'success');
    } catch (err) {
        setStatus(err.message, 'error');
    }
});

init();