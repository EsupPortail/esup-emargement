/*
 * Surveillants externes : pages externe/presence.html et externe/qrCode.html,
 * et page gestionnaire manager/surveillantExterne/list.html (personne déjà connue).
 * Pas d'app.js dans les pages externes : il ouvre des connexions réservées aux utilisateurs internes.
 * Les adresses et paramètres viennent des attributs data-* de <body>.
 */
(function () {
    'use strict';

    var data = document.body.dataset;

    // ---------- Double badgeage : envoi du formulaire au changement ----------
    function initDoubleBadgeage() {
        var interrupteur = document.getElementById('doubleBadgeage');
        if (interrupteur) {
            interrupteur.addEventListener('change', function () {
                document.getElementById('formDouble').submit();
            });
        }
    }

    // ---------- Ajout d'une personne (session libre) ----------
    function initAjout() {
        var bouton = document.getElementById('ajoutToggle');
        if (!bouton) { return; }
        bouton.addEventListener('click', function () {
            var zone = document.getElementById('ajoutZone');
            zone.classList.toggle('d-none');
            if (!zone.classList.contains('d-none')) { document.getElementById('ajoutEppn').focus(); }
        });
    }

    // ---------- Rafraîchissement liste, compteur et photos ----------
    function initRafraichissement() {
        var url = data.etatUrl;
        if (!url) { return; }
        var derniere = null;
        function occupe() {
            var liste = document.getElementById('listeInscrits');
            var actif = document.activeElement;
            return document.hidden || !liste
                || liste.querySelector('details[open]') !== null
                || (actif && liste.contains(actif) && /^(INPUT|TEXTAREA|SELECT)$/.test(actif.tagName));
        }
        function actualiser() {
            fetch(window.location.pathname + window.location.search, { credentials: 'same-origin' })
                .then(function (r) { return r.text(); })
                .then(function (html) {
                    var doc = new DOMParser().parseFromString(html, 'text/html');
                    ['listeInscrits', 'nbPresents'].forEach(function (id) {
                        var nouveau = doc.getElementById(id), actuel = document.getElementById(id);
                        if (nouveau && actuel) { actuel.innerHTML = nouveau.innerHTML; }
                    });
                }).catch(function () {});
        }
        function verifier() {
            if (document.hidden) { return; }
            fetch(url, { credentials: 'same-origin', cache: 'no-store' })
                .then(function (r) { if (!r.ok) { throw new Error(r.status); } return r.text(); })
                .then(function (empreinte) {
                    if (derniere === null) { derniere = empreinte; return; }
                    if (empreinte !== derniere && !occupe()) { derniere = empreinte; actualiser(); }
                }).catch(function () {});
        }
        verifier();
        setInterval(verifier, 4000);
    }

    // ---------- Scan de QR code par la caméra ----------
    function initScan() {
        var url = data.scanUrl;
        var bascule = document.getElementById('scanToggle');
        if (!url || !bascule) { return; }
        var invitation = data.invitation;
        var zone = document.getElementById('scanZone');
        var video = document.getElementById('scanVideo');
        var canvas = document.getElementById('scanCanvas');
        var message = document.getElementById('scanMessage');
        var stream = null, running = false, last = '', lastAt = 0;

        function envoyer(value) {
            var body = new URLSearchParams();
            body.append('invitation', invitation);
            body.append('value', value);
            return fetch(url, { method: 'POST', body: body, credentials: 'same-origin' })
                .then(function (r) { return r.ok ? r.json() : { message: 'Erreur ' + r.status }; })
                .then(function (j) { message.textContent = j.message; })
                .catch(function () { message.textContent = 'Erreur réseau.'; });
        }
        function boucle() {
            if (!running) { return; }
            if (video.readyState === video.HAVE_ENOUGH_DATA) {
                canvas.width = video.videoWidth; canvas.height = video.videoHeight;
                var ctx = canvas.getContext('2d');
                ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
                var img = ctx.getImageData(0, 0, canvas.width, canvas.height);
                var code = jsQR(img.data, img.width, img.height);
                // Même code ignoré pendant 5 secondes
                if (code && code.data && (code.data !== last || Date.now() - lastAt > 5000)) {
                    last = code.data; lastAt = Date.now();
                    envoyer(code.data);
                }
            }
            requestAnimationFrame(boucle);
        }
        function arreter() {
            running = false;
            if (stream) { stream.getTracks().forEach(function (t) { t.stop(); }); stream = null; }
        }
        bascule.addEventListener('click', function () {
            zone.classList.remove('d-none');
            if (running) { return; }
            navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } }).then(function (s) {
                stream = s; video.srcObject = s; video.play(); running = true; boucle();
            }).catch(function () {
                message.textContent = 'Caméra inaccessible : autorisez-la dans le navigateur (HTTPS requis).';
            });
        });
        document.getElementById('scanStop').addEventListener('click', function () {
            arreter(); window.location.reload();
        });
        window.addEventListener('pagehide', arreter);
    }

    // ---------- Page du QR code de session ----------
    function initQrCode() {
        var url = data.qrUrl;
        var img = document.getElementById('imgQrCode');
        if (!url || !img) { return; }
        var delai = parseInt(data.qrDelai, 10) || 5000;
        function charger() {
            fetch(url, { credentials: 'same-origin' })
                .then(function (r) { if (!r.ok) { throw new Error(r.status); } return r.text(); })
                .then(function (t) { img.setAttribute('src', 'data:image/svg+xml;base64,' + t.trim()); })
                .catch(function () {});
        }
        charger();
        var timer = setInterval(charger, delai);
        window.addEventListener('pagehide', function () { clearInterval(timer); });

        // Plein écran : masque la barre, Échap pour quitter
        var scene = document.getElementById('qrStage');
        var btn = document.getElementById('btnQrFullscreen');
        if (!scene.requestFullscreen) { btn.style.display = 'none'; return; }
        btn.addEventListener('click', function () {
            if (document.fullscreenElement) { document.exitFullscreen(); } else { scene.requestFullscreen(); }
        });
        document.addEventListener('fullscreenchange', function () {
            btn.textContent = document.fullscreenElement ? 'Quitter le plein écran' : 'Plein écran';
        });
    }

    // ---------- Gestionnaire : une personne déjà connue préremplit l'invitation ----------
    function initPersonneConnue() {
        var choix = document.getElementById('externeConnu');
        if (!choix) { return; }
        choix.addEventListener('change', function () {
            var option = choix.options[choix.selectedIndex];
            if (!option || !option.value) { return; }
            document.getElementById('externeNom').value = option.dataset.nom || '';
            document.getElementById('externePrenom').value = option.dataset.prenom || '';
            document.getElementById('externeEmail').value = option.value;
        });
    }

    initDoubleBadgeage();
    initAjout();
    initRafraichissement();
    initScan();
    initQrCode();
    initPersonneConnue();
})();
