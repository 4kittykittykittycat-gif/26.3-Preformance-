Eaglercraft Online (Minecraft {game})
=====================================

Don't share or upload this folder: it contains Minecraft's own code and files, which belong to
Mojang. Not affiliated with or endorsed by Mojang or Microsoft.

Any static web server can serve it: serve this folder and open index.html. A sub-folder works too.

  * HTTPS or localhost. Over plain HTTP from another machine the browser keeps nothing between
    visits and has no fast storage for worlds.
  * Send .wasm as application/wasm, and turn on gzip or brotli for .wasm, .js and .json.
  * Faster with these two headers on every response:

      Cross-Origin-Opener-Policy: same-origin
      Cross-Origin-Embedder-Policy: require-corp

    The .htaccess in this folder sets all of it for Apache.

It needs a current Chrome or Edge with WebGL 2.

LICENSE.txt: the licence of the open source software in it.
