const GAS_URL = 'https://script.google.com/macros/s/AKfycbzVYPJTTEU3JSgtWtaNbEZlUexxo0NL183--537a5objGmKqFZv9fLvOI-Hq7WgNqHQ/exec';
const VK_CONFIRMATION = '17bffcde';

export default {
  async fetch(request, env, ctx) {
    if (request.method !== 'POST') return new Response('ok');
    const body = await request.text();
    try {
      const data = JSON.parse(body);
      if (data.type === 'confirmation') {
        return new Response(VK_CONFIRMATION, { status: 200 });
      }
      ctx.waitUntil(
        fetch(GAS_URL, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: body,
          redirect: 'follow'
        })
      );
    } catch (e) {}
    return new Response('ok', { status: 200 });
  }
};
