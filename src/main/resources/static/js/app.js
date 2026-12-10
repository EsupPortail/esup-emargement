/* ==========================================================================
 *   1. Variables partagées et utilitaires
 *   2. Composants UI (SlimSelect, SunEditor, modales, fichiers)
 *   3. Calendrier (FullCalendar)
 *   4. Présence / QR code / SSE
 *   5. Statistiques
 *   6. ADE (Quercus Treeview, import d'événements, affinage)
 *   7. DataTables
 *   8. Initialisation par page (DOMContentLoaded)
 *   9. Écouteurs HTMX
 *
 *   Version sans jQuery : DOM natif, fetch, Bootstrap 5 (API JavaScript).
 * ========================================================================== */


/* ==========================================================================
 * 1. Variables partagées et utilitaires
 * ========================================================================== */
var ID = function() {
    return '_' + Math.random().toString(36).substr(2, 9);
};
var allSelect = selectAll;
var suneditor0 = null;
var sortDate;
var editor1 = null; // SunEditor du PDF de convocation
var editor2 = null; // SunEditor du corps de l'e-mail
let slimSelectInstance = null;

//==jQuery remove()
function remove(id) {
    var elem = document.getElementById(id);
    if (elem != null) {
        return elem.parentNode.removeChild(elem);
    }
}

function backToTop() {
    if (scrollTop == 'true') {
        document.body.scrollTop = 0;
        document.documentElement.scrollTop = 0;
    }
}

function stripHTMLTagsUsingDOM(html) {
    const tempDiv = document.createElement('div');
    tempDiv.innerHTML = html;
    return tempDiv.textContent || tempDiv.innerText || "";
}

// ---------- Petits utilitaires DOM (remplacent les raccourcis jQuery) ----------
function setFieldValue(id, value) {
    var el = document.getElementById(id);
    if (el) el.value = value;
}

function setText(id, value) {
    var el = document.getElementById(id);
    if (el) el.textContent = value;
}

function hideAll(selector) {
    document.querySelectorAll(selector).forEach(function(el) { el.style.display = 'none'; });
}

function showAll(selector) {
    document.querySelectorAll(selector).forEach(function(el) { el.style.display = ''; });
}

function onId(id, eventName, handler) {
    var el = document.getElementById(id);
    if (el) el.addEventListener(eventName, handler);
}

// En-têtes CSRF Spring Security si les balises <meta name="_csrf"> / "_csrf_header" sont présentes
function csrfHeaders() {
    var token = document.querySelector('meta[name="_csrf"]');
    var header = document.querySelector('meta[name="_csrf_header"]');
    var headers = { "X-Requested-With": "XMLHttpRequest" };
    if (token && header) {
        headers[header.content] = token.content;
    }
    return headers;
}

// Équivalent de $(el).load(url) : charge un fragment HTML dans l'élément.
// Renvoie false si l'élément n'existe pas. Attention : les <script> du fragment ne sont pas exécutés.
async function loadInto(el, url) {
    if (!el) return false;
    const response = await fetch(url, {
        credentials: "same-origin",
        headers: { "X-Requested-With": "XMLHttpRequest" }
    });
    if (!response.ok) throw new Error("HTTP " + response.status);
    el.innerHTML = await response.text();
    return true;
}

//Récupération des paramètres GET
function $_GET(param) {
    var vars = {};
    window.location.href.replace(location.hash, '').replace(
        /[?&]+([^=&]+)=?([^&]*)?/gi, // regexp
        function(m, key, value) { // callback
            vars[key] = value !== undefined ? value : '';
        }
    );

    if (param) {
        return vars[param] ? vars[param] : null;
    }
    return vars;
}

function deleteParam(urlLocation, name) {
    const url = new URL(urlLocation);
    url.searchParams.delete(name);
    return url.toString();
}

function confirmSubmission() {
    return confirm("Confirrmez-vous cette action?");
}

function updateHidden() {
    var includeLogo = document.getElementById('includeLogo');
    var isChecked = includeLogo != null && includeLogo.checked;
    setFieldValue('hiddenIncludeLogo', isChecked ? 'true' : 'false');
}

function copySelectedIds(targetFieldId, formId) {
    var selected = [];

    document.querySelectorAll("input[name='case']:checked").forEach(function(checkbox) {
        selected.push(checkbox.value);
    });

    // Remplit le champ caché du formulaire concerné
    document.getElementById(targetFieldId).value = selected.join(",");

    // Vérif pour éviter d'envoyer une sélection vide SI on a choisi "selected"
    var formElement = document.getElementById(formId);
    var checkedRadio = formElement.querySelector('input[name="population"]:checked');

    if (checkedRadio && checkedRadio.value === 'selected' && selected.length === 0) {
        alert("Aucun étudiant sélectionné ! Veuillez cocher des étudiants dans la liste.");
        event.preventDefault();
    }
}


/* ==========================================================================
 * 2. Composants UI
 * ========================================================================== */

// ---------- SlimSelect ----------
function initSlimSelects() {
    document.querySelectorAll('select.slimSelectClass').forEach(function(el) {
        if (!el.slimSelect) { // prevent double init
            el.slimSelect = new SlimSelect({
                select: el,
                placeholder: el.getAttribute('data-placeholder') || 'Choisir...'
            });
        }
    });
}

// Page d'extraction : (ré)initialise les SlimSelect, en détruisant l'ancienne instance si besoin
function initExtractionSelects() {
    if (document.getElementById('extractionPage') === null) return;
    const slimConfigs = [
        { elements: ['codCmp', 'sessionEpreuve', 'sessionEpreuveLdap', 'sessionEpreuveGroupe', 'sessionEpreuveCsv', 'groupe', 'sessionLocationCsv', 'sessionLocationLdap', 'sessionLocationGroupe', 'sessionLocation'] },
        { elements: ['codSes', 'codAnu'], options: { showSearch: false } },
        { elements: ['codEtp', 'codElp', 'codExtGpe'], options: { allowDeselect: true, enabled: true } }
    ];
    slimConfigs.forEach(config => {
        config.elements.forEach(id => {
            const element = document.getElementById(id);
            if (!element) return;
            if (element.slim) {
                element.slim.destroy();
            }
            const options = config.options || {};
            const slim = new SlimSelect({ select: `#${id}`, ...options });
            if (options.enabled) {
                slim.enable();
            }
            element.slim = slim;
        });
    });
}

function initPageSlimSelects() {
    initExtractionSelects();

    const slimSelectConfigs = [
        { id: 'suList', placeholder: 'Rechercher Utilisateur' },
        { id: 'gpId', placeholder: 'Rechercher groupe' },
        { id: 'sessionLocationExpected', placeholder: 'Rechercher Lieu' },
        { id: 'sessionLocationExpected2', placeholder: 'Rechercher Lieu' },
        { id: 'blackListGroupe', placeholder: 'Rechercher Groupe' },
        { id: 'motifAbsence' },
        { id: 'my-select' }
    ];
    slimSelectConfigs.forEach(config => {
        if (document.getElementById(config.id)) {
            new SlimSelect({
                select: `#${config.id}`,
                placeholder: config.placeholder
            });
        }
    });

    //Groupes
    if (document.getElementById('addMembersGroupe') != null) {
        ['sessionEpreuveGroupes', 'groupes', 'groupes2'].forEach(function(id) {
            if (document.getElementById(id) != null) {
                new SlimSelect({
                    select: '#' + id,
                    placeholder: '--Choisir--'
                });
            }
        });
    }
}

// ---------- SunEditor ----------
function createSunEditor(id) {
    const p = SUNEDITOR.plugins;
    return SUNEDITOR.create(document.getElementById(id), {
        plugins: [p.font, p.fontSize, p.blockStyle, p.fontColor, p.backgroundColor,
                  p.align, p.hr, p.list, p.link, p.image],
        width: '100%',
        height: '150px',
        buttonList: [
            ['font', 'fontSize', 'blockStyle'],
            ['bold', 'underline', 'italic'],
            ['fontColor', 'backgroundColor'],
            ['align', 'hr', 'list', 'link', 'image'],
            ['codeView']
        ]
    });
}

function initConvocationEditors() {
    if (document.getElementById("pdfArea") != null) {
        editor1 = createSunEditor('pdfArea');
        editor2 = createSunEditor('emailArea');
    }
}

//Configs (AppliConfig)
function initConfigForm() {
    if (document.getElementById('valeur') == null) return;
    suneditor0 = createSunEditor('valeur');
    var appliConfig = document.getElementById('configForm');
    if (appliConfig != null) {
        appliConfig.addEventListener('submit', function(e) {
            e.preventDefault();
            var radioType = document.querySelectorAll('input[type=radio][name=type]:checked')[0].value;
            if (radioType == "HTML") {
                document.getElementById("valeur").value = suneditor0.$.html.get();
            }
            appliConfig.submit();
        });
    }
}

function initHelpForm() {
    var helpForm = document.getElementById('helpForm');
    if (helpForm != null) {
        var suneditor = createSunEditor('value');
        helpForm.addEventListener('submit', function(e) {
            e.preventDefault();
            document.getElementById("value").value = suneditor.getContents();
            helpForm.submit();
        });
    }
}

// Communication : synchronise les contenus PDF quand on coche "inclure le PDF"
function initCommunicationPdf() {
    var includePdf = document.getElementById("includePdf");
    if (includePdf) {
        includePdf.addEventListener("change", function() {
            var htmltemplate = document.getElementById("htmltemplate");
            htmltemplate.value = editor1.getContents();
            var htmltemplatePdf = document.getElementById("htmltemplatePdf");
            htmltemplatePdf.value = editor1.getContents();
        });
    }
}

// ---------- Absence étudiant (vue user) ----------
function initAbsenceEtudiantForm() {
    const fileInput = document.getElementById('absenceFiles');
    const dateDebut = document.getElementById('absenceDateDebut');
    const dateFin = document.getElementById('absenceDateFin');

    if (fileInput) {
        fileInput.addEventListener('change', function() {
            const max = parseInt(fileInput.dataset.maxBytes, 10);
            const tooBig = max > 0 && Array.from(fileInput.files).some(file => file.size > max);
            fileInput.setCustomValidity(
                tooBig ? 'Chaque justificatif doit faire ' + fileInput.dataset.maxLabel + ' au maximum.' : ''
            );
            if (tooBig) {
                fileInput.reportValidity();
            }
        });
    }

    if (dateDebut && dateFin) {
        const dateMinFin = dateFin.min;
        dateDebut.addEventListener('change', function() {
            dateFin.min = dateDebut.value > dateMinFin ? dateDebut.value : dateMinFin;
        });
    }

    const heureDebut = document.getElementById('absenceHeureDebut');
    const heureFin = document.getElementById('absenceHeureFin');
    const recap = document.getElementById('absenceRecapPeriode');
    if (dateDebut && dateFin && heureDebut && heureFin) {
        const formatJour = function(valeur) {
            return valeur ? valeur.split('-').reverse().join('/') : '...';
        };
        const majPeriode = function() {
            const memeJour = dateDebut.value && dateDebut.value === dateFin.value;
            const horairesIncoherents = memeJour && heureDebut.value && heureFin.value && heureFin.value <= heureDebut.value;
            heureFin.setCustomValidity(horairesIncoherents ? "L'heure de fin doit être postérieure à l'heure de début." : '');
            if (recap) {
                recap.textContent = dateDebut.value && dateFin.value
                    ? 'Période déclarée : du ' + formatJour(dateDebut.value) + ' à ' + (heureDebut.value || '00:00')
                        + ' au ' + formatJour(dateFin.value) + ' à ' + (heureFin.value || '23:59')
                    : '';
            }
        };
        [dateDebut, dateFin, heureDebut, heureFin].forEach(function(champ) {
            champ.addEventListener('change', majPeriode);
        });
    }
}

function initPersonFormationType() {
	var hidden = document.getElementById("formationType");
	var radios = document.querySelectorAll('input[name="regimeChoice"]');
	if (!hidden || !radios.length) {
		return;
	}

	function syncFormationType() {
		var selected = document.querySelector('input[name="regimeChoice"]:checked');
		if (selected) {
			hidden.value = selected.value;
		}
	}

	radios.forEach(function (radio) {
		radio.addEventListener("change", syncFormationType);
	});
	var form = hidden.closest("form");
	if (form) {
		form.addEventListener("submit", syncFormationType);
	}
}
function initPersonIdentifiantLock() {
	var radios = document.querySelectorAll('input[name="lockSyncLdap"]');
	var warning = document.getElementById("identifiantUnlockWarning");
	var eppn = document.getElementById("eppn");
	var numIdentifiant = document.getElementById("numIdentifiant");
	var type = document.getElementById("type");
	if (!radios.length) {
		return;
	}

	function syncIdentifiantLock() {
		var selected = document.querySelector('input[name="lockSyncLdap"]:checked');
		var locked = selected && selected.value === "true";
		if (eppn) {
			eppn.readOnly = locked;
			eppn.classList.toggle("identifiant-locked", locked);
		}
		if (numIdentifiant) {
			numIdentifiant.readOnly = locked;
			numIdentifiant.classList.toggle("identifiant-locked", locked);
		}
		if (type) {
			type.readOnly = locked;
			type.classList.toggle("identifiant-locked", locked);
		}
		if (warning) {
			warning.classList.toggle("d-none", locked);
		}
	}

	radios.forEach(function (radio) {
		radio.addEventListener("change", syncIdentifiantLock);
	});
	syncIdentifiantLock();
}

function initPersonStatusLock() {
	var radios = document.querySelectorAll('input[name="lockSyncAde"]');
	var statusFields = document.querySelectorAll(
		'input[name="regimeChoice"], #formationTypeAutre, input[name="isBoursier"], input[name="hasTierTempory"], input[name="isRSE"]'
	);
	if (!radios.length || !statusFields.length) {
		return;
	}

	function syncStatusLock() {
		var selected = document.querySelector('input[name="lockSyncAde"]:checked');
		var locked = selected && selected.value === "true";
		statusFields.forEach(function (field) {
			if (field.type === "text") {
				field.readOnly = locked;
				field.classList.toggle("identifiant-locked", locked);
			} else {
				field.disabled = locked;
			}
		});
	}

	radios.forEach(function (radio) {
		radio.addEventListener("change", syncStatusLock);
	});
	var form = radios[0].closest("form");
	if (form) {
		form.addEventListener("submit", function () {
			statusFields.forEach(function (field) {
				field.disabled = false;
			});
		});
	}
	syncStatusLock();
}

// ---------- Plugins divers ----------
function setupModal(modalId, fields) {
    const modal = document.getElementById(modalId);
    if (modal) {
        modal.addEventListener('show.bs.modal', event => {
            const button = event.relatedTarget;
            fields.forEach(({ attr, elementId }) => {
                const value = button.getAttribute(attr);
                const element = document.getElementById(elementId);
                if (element) {
                    if (element.tagName === 'INPUT') {
                        element.value = value;
                    } else {
                        element.textContent = value;
                    }
                }
            });
        });
    }
}

function initBootstrapAndPlugins() {
    //Couleur motif absence
    const picker = document.getElementById('colorPicker');
    const hex = document.getElementById('colorHex');

    if (picker !== null && hex !== null) {
        picker.addEventListener('input', function() {
            hex.value = this.value;
        });

        hex.addEventListener('input', function() {
            if (/^#[0-9a-fA-F]{6}$/.test(this.value)) {
                picker.value = this.value;
            }
        });
    }
    //enable tooltips
    const tooltipTriggerList = document.querySelectorAll('[data-bs-toggle="tooltip"]');
    [...tooltipTriggerList].map(tooltipTriggerEl => new bootstrap.Tooltip(tooltipTriggerEl));

    document.querySelectorAll('.contextualHelp').forEach(function(el) {
        el.addEventListener('mouseover', function() {
            bootstrap.Tooltip.getOrCreateInstance(this).show();
            this.title = '';
        });
    });
}

function showInitialModals() {
    [
        ['#modalBilanCsvBody', '#modalBilanCsv'], //Messages modal bilan CSV
        ['#modalMsg', '#modalMsg'],
        ['#modalUser', '#modalUser']
    ].forEach(function(pair) {
        if (document.querySelector(pair[0]) != null) {
            var modalEl = document.querySelector(pair[1]);
            if (modalEl != null) {
                bootstrap.Modal.getOrCreateInstance(modalEl).show();
            }
        }
    });
}

// ---------- Fichiers (filepond) ----------
function initializeFileInput(fileInput) {
    const images = document.getElementById('inputFilePond');
    if (images != null) {
        FilePond.create(document.getElementById('inputFilePond'), {
            allowMultiple: true,
            storeAsFile: true,
            labelIdle:
                'Glissez plusieurs images ici ou <span class="filepond--label-action">parcourir</span>',
            labelFileRemove: 'Supprimer',
            credits: false
        });
    }
}

// ---------- Cases à cocher ----------
// Sélection multiple avec champs cachés (checkedValues / checkedValues2)
function checkAll() {
    var all = document.getElementById('selectAllCheckbox');
    var hiddenInput = document.getElementById('checkedValues');
    var hiddenInput2 = document.getElementById('checkedValues2');
    var hiddenInput3 = document.getElementById('checkedValues3');


    // Helper function to update the hidden input with selected values
    function updateHiddenInput() {
        let checkedCheckboxes = document.querySelectorAll('.checkboxes:checked');
        let values = Array.from(checkedCheckboxes).map(checkbox => checkbox.value);
        hiddenInput.value = values.join(',');
        if (hiddenInput2) {
            hiddenInput2.value = values.join(',');
        }
        if (hiddenInput3) {
            hiddenInput3.value = values.join(',');
        }
    }

    if (all != null) {
        all.addEventListener('change', function() {
            let checkboxes = document.querySelectorAll('.checkboxes');
            checkboxes.forEach(function(checkbox) {
                checkbox.checked = all.checked;
            });
            updateHiddenInput();
        });
    }

    // Add event listeners to individual checkboxes
    let checkboxes = document.querySelectorAll('.checkboxes');
    checkboxes.forEach(function(checkbox) {
        checkbox.addEventListener('change', function() {
            updateHiddenInput();
        });
    });
}

// Sélection des cases ".case" (liste d'identifiants dans #listeIds)
function initCaseSelection() {
    var idArray = [];
    var checkboxes = document.querySelectorAll('.case');
    var selectAll = document.getElementById("selectall");
    var listeIds = document.getElementById("listeIds");
    if (selectAll == null) return;

    selectAll.addEventListener("click", function() {
        idArray = [];
        for (var i = 0, n = checkboxes.length; i < n; i++) {
            if (!checkboxes[i].disabled) {
                checkboxes[i].checked = this.checked;
            }
        }
        idArray = Array.from(document.querySelectorAll("input[name='case']")).filter(function(checkbox) {
            return checkbox.checked;
        }).map(function(checkbox) {
            return checkbox.value;
        });
        if (listeIds != null) {
            listeIds.value = idArray;
        }
    });

    Array.from(checkboxes).forEach(function(link) {
        return link.addEventListener('click', function(event) {
            if (idArray.indexOf(this.value) < 0) {
                idArray.push(this.value);
            } else {
                idArray.splice(idArray.indexOf(this.value), 1);
            }
            if (!this.checked) {
                selectAll.checked = false;
            }
            if (listeIds != null) {
                listeIds.value = idArray;
            }
        });
    });
}

// "Tout sélectionner" des éléments non utilisés
function initNotUsedSelection() {
    const selectAllBox = document.getElementById('selectAll');
    const notUsedBoxes = () => document.querySelectorAll('.notUsed input[type=checkbox]');

    if (selectAllBox) {
        selectAllBox.addEventListener('click', function() {
            if (document.querySelectorAll('.notUsed').length === 0) return;
            notUsedBoxes().forEach(box => { box.checked = this.checked; });
        });
    }

    notUsedBoxes().forEach(function(box) {
        box.addEventListener('click', function() {
            if (!this.checked && selectAllBox) {
                selectAllBox.checked = false;
            }
        });
    });
}

// ---------- Clics délégués (présence, convocations) ----------
function initDelegatedClicks() {
    document.addEventListener('click', function(event) {
        if (event.target.matches('.presenceCheck')) {
            var isPresent = event.target.checked;
            var isPresentValue = isPresent + ',' + event.target.value;
            updatePresence(emargementContextUrl + "/updatePresents", isPresentValue, null);
        }
        if (event.target.matches('.presenceChecker')) {
            var isPresent = event.target.checked;
            var isPresentValue = isPresent + ',' + event.target.value;
            updatePresence(emargementContextUrl + "/updatePresentsTagChecker", isPresentValue, null);
        }
        if (event.target.matches('#pdfPreview')) {
            var htmltemplate = document.getElementById("htmltemplate");
            htmltemplate.value = editor1.getContents();
            var formPdfConvoc = document.getElementById("formPdfConvoc");
            formPdfConvoc.submit();
        }
        if (event.target.matches('#submitEmailConvocation')) {
            event.preventDefault();
            fillMailFields();
            var sendConvocation = document.getElementById("sendConvocation");
            var subject = document.getElementById("subject");
            var isPreviewPdfOk = document.getElementById("isPreviewPdfOk");
            if (subject.value.length == 0) {
                alert("Vous devez rentrer un sujet");
            } else if (isPreviewPdfOk != null && !isPreviewPdfOk.checked) {
                alert("Vous devez valider le PDF de convocation");
            } else if (sendConvocation != null) {
                sendConvocation.submit();
            } else if (document.getElementById("sendCommunication") != null) {
                document.getElementById("sendCommunication").submit();
            }
        }
        if (event.target.matches('#submitEmailConvsignes')) {
            event.preventDefault();
            fillMailFields();
            var sendConsignes = document.getElementById("sendConsignes");
            var subject = document.getElementById("subject");
            var isPreviewPdfOk = document.getElementById("isPreviewPdfOk");
            if (subject.value.length == 0) {
                alert("Vous devez rentrer un sujet");
            } else if (!isPreviewPdfOk.checked) {
                alert("Vous devez valider le PDF de consignes");
            } else {
                sendConsignes.submit();
            }
        }
    }, false);
}

// Recopie le contenu des éditeurs dans les champs cachés du formulaire d'e-mail
function fillMailFields() {
    document.getElementById("bodyMsg").value = editor2.getContents();
    document.getElementById("htmltemplatePdf").value = editor1.getContents();
}

// ---------- Formulaires d'import (export inscrits, LDAP, groupe, CSV) ----------
function initImportForms() {
    var submitExport = document.getElementById('submitExport');
    var importBtn;
    var nbSelected;
    var isChecked = function(id) {
        var el = document.getElementById(id);
        return el != null && el.checked;
    };

    if (submitExport) {
        importBtn = document.getElementById('import');
        hideAll(".statusExport");
        importBtn.addEventListener('click', function(e) {
            var sessionEpreuve = document.getElementById('sessionEpreuve');
            if (sessionEpreuve.value == "") {
                e.preventDefault();
                alert("Vous devez choisir une Session!");
            } else {
                showAll(".statusExport");
                submitExport.submit();
            }
        });
    }

    var importUsersLdapform = document.getElementById('importUsersLdapform');
    if (importUsersLdapform != null) {
        importBtn = document.getElementById('importLdap');
        nbSelected = document.querySelectorAll("#usersGroupLdap option:checked").length;
        hideAll(".statusExportLdap");
        importBtn.addEventListener('click', function(e) {
            var importAgents = isChecked("importTagchecker");
            var sessionEpreuveLdap = document.getElementById('sessionEpreuveLdap');
            if (sessionEpreuveLdap.value == "" && !importAgents) {
                e.preventDefault();
                alert("Vous devez choisr une Session!");
            } else {
                if (nbSelected > 0) {
                    showAll(".statusExportLdap");
                    importUsersLdapform.submit();
                }
            }
        });
    }

    var importGroupe = document.getElementById('importGroupe');
    hideAll(".statusExportGroupe");
    if (importGroupe != null) {
        importGroupe.addEventListener('click', function(e) {
            var sessionEpreuve = document.getElementById('sessionEpreuveGroupe');
            if (sessionEpreuve.value == "") {
                e.preventDefault();
                alert("Vous devez choisr une Session!");
            } else {
                showAll(".statusExportGroupe");
                submitExport.submit();
            }
        });
    }

    var importCsv = document.getElementById('importCsv');
    hideAll(".statusExportCsv");
    if (importCsv != null) {
        importCsv.addEventListener('click', function(e) {
            var importAgents = isChecked("importTagchecker");
            var sessionEpreuve = document.getElementById('sessionEpreuveCsv');
            if (sessionEpreuve.value == "" && !importAgents) {
                e.preventDefault();
                alert("Vous devez choisr une Session!");
            } else {
                showAll(".statusExportCsv");
                submitExport.submit();
            }
        });
    }

    onId('selectAll', 'click', function() {
        var selectedItems = 0;
        var nbSelected = document.querySelectorAll("#usersGroupLdap option:checked").length;
        document.querySelectorAll('#usersGroupLdap option').forEach(function(option) {
            if (!option.disabled && option.value != '') {
                option.selected = (nbSelected == 0);
                var sizeEl = document.getElementById("ldapMembersSize");
                selectedItems = option.selected ? (sizeEl ? sizeEl.textContent : '') : 0;
            }
        });
        setText("selectedUsers", selectedItems);
    });

    document.querySelectorAll('#usersGroupLdap option').forEach(function(option) {
        option.addEventListener('click', function() {
            nbSelected = document.querySelectorAll("#usersGroupLdap option:checked").length;
            setText("selectedUsers", nbSelected);
        });
    });
}

// ---------- Navigation (selects qui rechargent la page) ----------
function initNavigationSelects() {
    //select context
    var selectContext = document.getElementById('selectContext');
    if (selectContext != null) {
        selectContext.addEventListener("change", function() {
            var selected = this.options[this.selectedIndex];
            var text = selected ? selected.textContent.trim() : "";
            if (text == "Ordre") {
                window.location.href = this.value;
            } else {
                this.form.submit();
            }
        });
    }

    //Changement année univ
    onId("anneeUnivSelect", "change", function() {
        var annee = this.value;
        var ctxSel = document.getElementById("statContextSelect");
        window.location.href = window.location.pathname + "?anneeUniv=" + annee
            + (ctxSel && ctxSel.value ? "&ctx=" + encodeURIComponent(ctxSel.value) : "");
    });

    //Stats de connexion : filtre par contexte
    onId("statContextSelect", "change", function() {
        var annee = document.getElementById("anneeUnivSelect")?.value;
        window.location.href = window.location.pathname + "?anneeUniv=" + annee
            + (this.value ? "&ctx=" + encodeURIComponent(this.value) : "");
    });

    //ADE : changement de projet
    [['projetParam', 'params'], ['projetTasks', 'tasks'], ['projetSalles', 'salles']].forEach(function(pair) {
        onId(pair[0], "change", function() {
            window.location.href = emargementContextUrl + "/manager/adeCampus/" + pair[1] + "?idProjet=" + this.value;
        });
    });

    onId("clearFilters", "click", function() {
        window.location.href = window.location.origin + window.location.pathname;
    });
}

// ---------- Pagination : option "Tous" ----------
function initPaginationAll() {
    var pagination = document.getElementById('pagination');
    if (pagination == null) return;

    if (allSelect != null && allSelect > 10) {
        var loc = window.location;
        var dataUrl = loc.pathname;
        var allSelectUrl = "";
        if (loc.search == "") {
            allSelectUrl = dataUrl + "?size=" + allSelect;
        } else {
            var url = new URL(loc);
            var search_params = new URLSearchParams(url.search);
            search_params.set('size', allSelect);
            url.search = search_params;
            allSelectUrl = url.pathname + url.search;
        }
        pagination.querySelectorAll('select').forEach(function(select) {
            var option = new Option('Tous', allSelect);
            option.dataset.pageSizeUrl = allSelectUrl;
            select.prepend(option);
        });
    }

    var sizeSelected = ($_GET("size") != null) ? $_GET("size") : allSelect;
    pagination.querySelectorAll('option').forEach(function(option) {
        if (option.value == sizeSelected) {
            option.setAttribute('selected', 'selected');
            option.selected = true;
        }
    });
}

// ---------- Procuration ----------
function initProxy() {
    function selectSubstitute(value) {
        var option = document.querySelector("#substituteId option[value=\"" + CSS.escape(value) + "\"]");
        if (option) option.selected = true;
    }

    document.addEventListener('click', function(e) {
        var trigger = e.target.closest('.proxyPersonCheck');
        if (!trigger) return;
        e.preventDefault();
        var splitProxy = null;

        if (trigger.getAttribute("data-whatever") === null) {
            splitProxy = trigger.value.split(",");
            selectSubstitute('');
        } else {
            splitProxy = trigger.getAttribute("data-whatever").split(",");
            selectSubstitute(splitProxy[2]);
        }

        setText("procurationPerson", splitProxy[1]);
        setFieldValue("tcId", splitProxy[0]);

        const offcanvasElementList = document.getElementById('offcanvasExample');
        const offcanvasList = new bootstrap.Offcanvas(offcanvasElementList);
        offcanvasList.show();
    });

    if (document.getElementById('substituteId') != null) {
        new SlimSelect({
            select: '#substituteId'
        });
    }
}

// ---------- Suppression d'un tagCheck ----------
function initDeleteTagCheck() {
    document.addEventListener("click", function(e) {
        var button = e.target.closest(".btn-delete");
        if (!button) return;
        e.preventDefault();
        if (!confirm("Confirmez-vous la suppression ?")) {
            return;
        }
        var row = button.closest("tr");
        if (!row) return;
        var id = row.id;
        fetch(emargementContextUrl + "/supervisor/tagCheck/" + id, {
            method: "POST",
            credentials: "same-origin",
            headers: csrfHeaders()
        }).then(function(response) {
            if (!response.ok) throw new Error("HTTP " + response.status);
            var el = document.getElementById(id);
            if (el) el.remove();
        }).catch(function() {
            alert("Erreur lors de la suppression");
        });
    });
}

// ---------- Sessions : duplication (flatpickr multi-dates) ----------
function initDuplicateSessions() {
    const inputVisible = document.getElementById("datepicker");
    if (inputVisible == null) return;

    const badgesContainer = document.getElementById("badgesContainer");

    // Met à jour les badges visibles avec un format lisible
    function updateDisplay(selectedDates) {
        badgesContainer.innerHTML = "";
        selectedDates.forEach(date => {
            const options = { weekday: 'short', year: 'numeric', month: 'long', day: 'numeric' };
            const literal = date.toLocaleDateString('fr-FR', options);
            const iso = date.toISOString().split('T')[0];

            const badge = document.createElement('span');
            badge.className = "badge bg-primary me-2 mb-2 badge-date";
            badge.innerHTML = `
                ${literal}
                <button type="button" class="btn-close btn-close-white btn-sm ms-2" aria-label="Supprimer" data-date="${iso}"></button>
            `;
            badgesContainer.appendChild(badge);
        });
    }

    const fp = flatpickr(inputVisible, {
        mode: "multiple",
        dateFormat: "Y-m-d", // format technique (pour le hidden)
        locale: "fr",
        altInput: false, // désactivé car on veut gérer nous-mêmes l'affichage
        onChange: updateDisplay
    });

    // Suppression d'une date via le badge
    badgesContainer.addEventListener("click", (e) => {
        if (e.target.classList.contains("btn-close")) {
            const dateToRemove = e.target.getAttribute("data-date");
            const newDates = fp.selectedDates.filter(d => d.toISOString().split('T')[0] !== dateToRemove);
            fp.setDate(newDates);
            updateDisplay(newDates);
        }
    });
}

// ---------- Liste de sessions : élément actif ----------
function initSessionListActive() {
    document.addEventListener('click', function(e) {
        const item = e.target.closest('.session-item');
        if (!item) return;
        document.querySelectorAll('.session-item')
            .forEach(el => el.classList.remove('active'));
        item.classList.add('active');
    });
}

// ---------- Autocomplete (Awesomplete + HTMX) ----------
function initAutocomplete() {
    if (!document.querySelector('#suPage, #presencePage, #userAppPage, #locationPage, #sessionEpreuvePage, #recherchePage, #addMembersPage, #extractionPage, #createSuperAdminPage, #createTagCheckPage, #createUserApp, #createAbsence, #assiduitePage, #tagChecksListPage')) {
        return;
    }

    var searchBoxes = document.querySelectorAll(".searchBox"); // Get all search inputs
    var formSearch = document.getElementById("formSearch");
    searchBoxes.forEach(function(searchBox) {
        var awesomplete = new Awesomplete(searchBox, { minChars: 3, maxItems: 100, autoFirst: true });

        searchBox.addEventListener("focus", function() {
            this.value = "";
        });

        document.body.addEventListener("htmx:afterSwap", function(event) {
            var searchResults = document.querySelector(`#${searchBox.getAttribute("hx-target").substring(1)}`);
            if (searchResults && event.detail.target === searchResults) {
                var items = Array.from(searchResults.getElementsByClassName("result-item"));
                var suggestions = items.map(item => ({
                    label: item.innerHTML,
                    value: item.dataset.value
                }));
                awesomplete.list = suggestions;
                searchResults.hidden = true;
            }
        });

        searchBox.addEventListener("awesomplete-selectcomplete", function(event) {
            var dataValue = event.text.value.trim();
            var selectedValue = dataValue.split("//")[0].trim();
            this.value = selectedValue;

            // Get the closest hidden input related to this search box
            var typeSearch = document.getElementById("typeSearch");
            if (typeSearch) {
                typeSearch.value = this.getAttribute("data-typeSearch") || "";
            }
            searchBoxes.forEach(input => {
                if (input !== searchBox) {
                    input.disabled = true;
                }
            });
            var splitResult = dataValue.split("//");
            if (document.querySelector("#createSuperAdminPage, #createTagCheckPage, #createUserApp, #createAbsence, #addMembersPage")) {
                this.value = splitResult[0].toString().trim();
                if (document.querySelector("#createTagCheckPage, #createUserApp, #createAbsence")) {
                    setFieldValue("eppn", splitResult[0].toString().trim());
                }
                if (document.getElementById("resultEppn")) {
                    setText("resultEppn", splitResult[1] + " " + splitResult[2]);
                }
                if (document.getElementById("tcIdentity")) {
                    setText("tcIdentity", splitResult[2].toString().trim() + ' ' + splitResult[1].toString().trim());
                }
            } else {
                if (document.getElementById("searchField")) {
                    var split3 = (splitResult[3] == undefined) ? '' : " // " + splitResult[3];
                    this.value = splitResult[1] + " " + splitResult[2] + split3;
                    setFieldValue("searchField", splitResult[1] + " " + splitResult[2] + split3);
                    setFieldValue("searchValue", splitResult[0]);
                } else if (document.getElementById("tagChecksListPage")) {
                    setFieldValue("eppn", splitResult[0].toString().trim());
                }
                formSearch.submit();
            }
        });
    });
}

function initCreateTagCheckForm() {
    var createTagCheckForm = document.getElementById("createTagCheckForm");
    if (createTagCheckForm != null) {
        createTagCheckForm.addEventListener("submit", function(e) {
            const eppn = document.getElementById("searchString").value.trim();
            const numIdentifiant = document.getElementById("numIdentifiant").value.trim();

            if (!eppn && !numIdentifiant) {
                e.preventDefault();
                alert("Veuillez renseigner soit l'Eppn, soit le N° identifiant.");
            }
        });
    }
}


/* ==========================================================================
 * 3. Calendrier (FullCalendar)
 * ========================================================================== */
function getCalendar(calendarEl, urlEvents, editable, initialView, useModal = false, initialDate = null) {
    const isMobile = () => window.innerWidth < 768;
    const fmtDate = d => d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
    const fmtTime = d => d.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });

    const VIEWS = {
        dayGridMonth: ['fa-calendar', 'Mois'],
        timeGridWeek: ['fa-calendar-week', 'Semaine'],
        timeGridDay:  ['fa-calendar-day', 'Jour'],
        listMonth:    ['fa-list', 'Planning']
    };
	const headerFor = () => ({
	    start: 'prev,next today', center: 'title',
	    end: Object.keys(VIEWS).join(',')
	});
	
    // ---------- QR code du modal ----------
    let calendarQrInterval = null;
    const stopCalendarQr = () => { clearInterval(calendarQrInterval); calendarQrInterval = null; };
    document.getElementById('eventModal')?.addEventListener('hidden.bs.modal', stopCalendarQr);

    // ---------- Modal de détail ----------
    function showEventModal(event) {
        const p = event.extendedProps;
        document.getElementById('eventModalTitle').textContent = event.title;

        let horaire = fmtDate(event.start);
        horaire += event.allDay
            ? ' · Journée'
            : ' · ' + fmtTime(event.start) + (event.end ? ' – ' + fmtTime(event.end) : '');

        const rows = [
            ['Horaire', horaire],
            ['Site', p.site],
            ['Salle', p.salle],
            ['Enseignant(s)', p.professeur]
        ].filter(r => r[1]);

        const body = document.getElementById('eventModalBody');
        body.replaceChildren();
        rows.forEach(([label, value]) => {
            const dt = document.createElement('dt');
            dt.className = 'col-4 text-muted fw-normal';
            dt.textContent = label;
            const dd2 = document.createElement('dd');
            dd2.className = 'col-8 fw-semibold';
            dd2.textContent = value;
            body.append(dt, dd2);
        });

        const qr = document.getElementById('eventModalQr');
        const img = document.getElementById('eventModalQrImg');
        stopCalendarQr();
        img.removeAttribute('src');
        qr.classList.toggle('d-none', !p.qrCodeAvailable);
        if (p.qrCodeAvailable) {
            const url = emargementContextUrl + '/user/qrCode/'
                + encodeURIComponent(p.qrEppn) + '/' + encodeURIComponent(p.qrSession);
            const load = () => getQrCodeSession(url, 'eventModalQrImg');
            load();
            calendarQrInterval = setInterval(load, qrcodeChange);
        }
        bootstrap.Modal.getOrCreateInstance(document.getElementById('eventModal')).show();
    }

    // ---------- Dropdown de vues (mobile uniquement) ----------
    const dd = document.createElement('div');
    dd.className = 'dropdown d-md-none position-absolute top-0 end-0';
    dd.innerHTML = `<button class="btn btn-outline-primary dropdown-toggle" data-bs-toggle="dropdown"></button>
        <ul class="dropdown-menu dropdown-menu-end">${Object.entries(VIEWS).map(([v, [i, l]]) =>
            `<li><button class="dropdown-item" data-view="${v}"><i class="fa-solid ${i} me-2"></i>${l}</button></li>`).join('')}</ul>`;
    dd.addEventListener('click', e => {
        const b = e.target.closest('[data-view]');
        if (b) calendar.changeView(b.dataset.view);
    });

    // Wrapper créé une seule fois ; si getCalendar est rappelé (changement du select), on nettoie l'ancien
    if (calendarEl._fc) {
        calendarEl._fc.destroy();
        calendarEl._dd.remove();
    } else {
        const wrap = document.createElement('div');
        wrap.className = 'position-relative';
        calendarEl.before(wrap);
        wrap.append(calendarEl);
    }
    calendarEl.parentElement.append(dd);

    // ---------- Calendrier ----------
    let wasMobile = isMobile();
    const calendar = new FullCalendar.Calendar(calendarEl, {
        height: 'auto',
        headerToolbar: headerFor(),
		headerToolbarClass: 'my-header-toolbar',
		toolbarSectionClass: 'my-toolbar-section',
		toolbarTitleClass: 'my-toolbar-title',
		buttonClass: 'my-toolbar-button',
        buttons: { today: 'Auj.', dayGridMonth: 'Mois', timeGridWeek: 'Semaine', timeGridDay: 'Jour', listMonth: 'Planning' },
        navLinks: true,
        editable: editable,
        allDayText: 'Journée',
        locale: 'fr',
        events: urlEvents,
        initialView: initialView || (isMobile() ? 'timeGridDay' : 'dayGridMonth'),
        initialDate: initialDate || undefined,
        slotMinTime: '07:00:00',
        slotMaxTime: '21:00:00',
        scrollTime: '08:00:00',

        eventDataTransform: e => { if (useModal) delete e.url; return e; },

        datesSet: info => {
            const [i, l] = VIEWS[info.view.type] || VIEWS.dayGridMonth;
            dd.querySelector('.dropdown-toggle').innerHTML = `<i class="fa-solid ${i} me-2"></i>${l}`;
        },

        eventClick: info => {
            if (!useModal) return;
            info.jsEvent.preventDefault();
            showEventModal(info.event);
        },
        eventContent: arg => {
            const view = arg.view.type;

            // Vue mois et planning : rendu natif FullCalendar
            if (view === 'dayGridMonth' || view.startsWith('list')) {
                return true;
            }

            const shortType = isMobile() && view === 'timeGridWeek';

            const w = document.createElement('div');
            w.className = 'fc-event-custom';

            const title = document.createElement('div');
            title.className = 'fc-event-title-custom';
            title.textContent = shortType
                ? (arg.event.extendedProps.typeSession || arg.event.title)
                : arg.event.title;
            w.appendChild(title);

            if (!shortType && arg.timeText) {
                const t = document.createElement('div');
                t.className = 'fc-event-time-custom';
                t.textContent = arg.timeText;
                w.appendChild(t);
            }

            const salle = arg.event.extendedProps.salle;
            if (!useModal && salle) {
                const d = document.createElement('div');
                d.className = 'fc-event-details';
                d.textContent = salle;
                w.appendChild(d);
            }

            return { domNodes: [w] };
        },
    });

    calendar.render();
    calendarEl._fc = calendar;
    calendarEl._dd = dd;
	
	if (calendarEl._ro) calendarEl._ro.disconnect();
	calendarEl._ro = new ResizeObserver(() => {
		if (isMobile() === wasMobile) return;
		wasMobile = isMobile();
		calendar.changeView(calendar.view.type, calendar.getDate());
	});
	calendarEl._ro.observe(calendarEl);
	
    return calendar;
}

function initCalendars() {
    const VIEW_MAP = { today: 'timeGridDay', week: 'timeGridWeek', month: 'dayGridMonth', planning: 'listMonth' };
    const setupCalendar = (calendarId, urlPath) => {
        const calendarEl = document.getElementById(calendarId);
        const viewCalendar = document.getElementById('viewCalendar');

        if (calendarEl) {
            if (viewCalendar) {
                const getParam = () => {
                    if (calendarId === 'calendar') {
                        return viewCalendar.value === 'mine' ? '?view=mine' : '';
                    } else if (calendarId === 'calendarAll') {
                        return viewCalendar.value ? `?view=${viewCalendar.value}` : '';
                    }
                    return '';
                };

                const updateCalendar = () => {
                    const paramCalendar = getParam();
                    getCalendar(calendarEl, `${emargementContextUrl}${urlPath}${paramCalendar}`, true, 'dayGridMonth', false, null);
                };
                viewCalendar.addEventListener("change", updateCalendar);
                updateCalendar();
            } else {
                getCalendar(calendarEl, `${emargementContextUrl}${urlPath}`, true, VIEW_MAP[viewCal] || 'listMonth', true, dateCal);
            }
        }
    };
    setupCalendar('calendar', '/manager/calendar/events');
    setupCalendar('calendarAll', '/superadmin/calendar/events');
    setupCalendar('calendarSup', '/supervisor/calendar/events');
    setupCalendar('userCalendar', '/user/calendar/events');
}


/* ==========================================================================
 * 4. Présence / QR code / SSE
 * ========================================================================== */
function updatePresence(url, numEtu, currentLocation, qrCodeCam = null) {
    var request = new XMLHttpRequest();
    var location = (currentLocation != null) ? "&currentLocation=" + currentLocation : "";
    request.open('GET', url + "?presence=" + numEtu + location, true);
    request.onload = function() {
        if (null != qrCodeCam) {
            qrCodeCam.setAttribute("data-qrcode-isvalid", "false");
        }

        if (request.status >= 200 && request.status < 400) {
            if ((document.getElementById("newbie") != null) || (null !== qrCodeCam)) {
                const data = JSON.parse(request.responseText);
                if (data != null) {
                    if (document.getElementById("newbie") != null) {
                        var tc = data[0];
                        var tagDate = moment(tc.tagDate).format('DD-MM-YYYY HH:mm:ss');
                        var info = moment(tc.sessionEpreuve.dateExamen).format('DD-MM-YYYY') + " // " +
                            tc.sessionEpreuve.nomSessionEpreuve + " // ";
                        document.getElementById("norole")?.classList.add("d-none");
                        document.getElementById("newbie")?.classList.remove("d-none");
                        setText("tagDate", tagDate);
                        setText("sessionNewbie", info);
                        var accordionNewbie = document.getElementById("accordionNewbie");
                        if (accordionNewbie) accordionNewbie.style.display = "none";
                    }

                    if (data.length > 0) {
                        // Il y a bien eu validation de la présence
                        // On affiche un message dans le canvas de la camera
                        // TODO Voir sous quelles conditions on efface ce message (fermeture/ré-ouverture de la fenêtre)
                        document.getElementById("qrCodeScanOk").style.display = "block";
                        if (null != qrCodeCam) {
                            // On affiche le cadre du QR code en vert (tant que l'on ne change pas de QRCode)
                            qrCodeCam.setAttribute("data-qrcode-isvalid", "true");
                        }
                    } else {
                        document.getElementById("qrCodeScanUnknown").style.display = "block";
                        if (null != qrCodeCam) {
                            // On affiche le cadre du QR code en vert (tant que l'on ne change pas de QRCode)
                            qrCodeCam.setAttribute("data-qrcode-isvalid", "true");
                        }
                    }
                }
            }
            deleteParam(window.location.href, "tc");
            setTimeout(function() {
                document.getElementById("displayedIdentity")?.classList.add("d-none");
            }, 2000);
        } else {
            if (null != qrCodeCam) {
                qrCodeCam.setAttribute("data-qrcode-isvalid", "false");
            }
            console.log("erreur du serveur!");
        }
    };
    request.send();
}

// Affiche le toast d'identité au clic sur ".userToast".
// Délégation unique sur document : fonctionne aussi pour les blocs rechargés, sans empiler d'écouteurs.
let userToastBound = false;
function displayToast() {
    if (userToastBound) return;
    userToastBound = true;

    document.addEventListener("click", function(event) {
        const trigger = event.target.closest(".userToast");
        if (!trigger) return;

        const toastLiveExample = document.getElementById('liveToast');
        if (toastLiveExample == null) return;

        const toast = bootstrap.Toast.getOrCreateInstance(toastLiveExample);
        var splitField = trigger.getAttribute("data-whatever").split("//");

        const photo = document.getElementById("photoPresent");
        var nom = "";
        var prenom = "";
        if (splitField[1] != "null") {
            nom = splitField[1];
            prenom = splitField[2];
        }
        if (photo) {
            photo.src = emargementContextUrl + "/supervisor/" + splitField[0] + "/photo";
            photo.alt = "Photo " + prenom + " " + nom;
        }
        setText("nomPresence", nom);
        setText("prenomPresence", prenom);
        if (splitField[3] != "null") {
            setText("numIdentifiantPresence", splitField[3]);
        }
        if (splitField[4] != "null") {
            setText("codeEtape", splitField[4]);
        }
        toast.show();
    });
}

function getQrCodeSession(url, idImg, mime) {
    fetch(url, { credentials: "same-origin" })
        .then(function(response) {
            if (!response.ok) throw new Error("HTTP " + response.status);
            return response.text();
        })
        .then(function(text) {
            var img = document.getElementById(idImg);
            if (img) img.setAttribute("src", "data:" + (mime || "image/png") + ";base64, " + text);
        })
        .catch(function(error) {
            console.error('Error:', error);
        });
}

// QR code affiché pour la session courante (rafraîchi périodiquement)
function initQrCodeDisplay() {
    var qrCodeDisplay = document.getElementById("qrCodeDisplay");
    if (qrCodeDisplay != null) {
        var url = emargementContextUrl + "/supervisor/qrCodeSession/" + currentLocation;
        getQrCodeSession(url, "imgQrCode", "image/svg+xml");
        setInterval(function() { getQrCodeSession(url, "imgQrCode", "image/svg+xml"); }, qrcodeChange);
    }
}

// Page de projection du QR : bouton plein écran (masque navbar et footer, Echap pour quitter)
function initQrFullscreen() {
    var stage = document.getElementById("qrStage");
    var btn = document.getElementById("btnQrFullscreen");
    if (!stage || !btn) return;
    if (!stage.requestFullscreen) {
        btn.style.display = "none";
        return;
    }
    btn.addEventListener("click", function() {
        if (document.fullscreenElement) {
            document.exitFullscreen();
        } else {
            stage.requestFullscreen();
        }
    });
    document.addEventListener("fullscreenchange", function() {
        btn.textContent = document.fullscreenElement ? "Quitter le plein écran" : "Plein écran";
    });
}

// Une seule connexion SSE par page, partagée entre la page de présence et le compteur d'imports ADE
let sseSource = null;
function getEventSource() {
    if (sseSource == null && !emargementContextUrl.includes("/all")) {
        sseSource = new EventSource(emargementContextUrl + `/supervisor/register/${ID()}`);
    }
    return sseSource;
}

// Page de présence : abonnement SSE et rechargement des blocs
function initPresencePage() {
    if (document.getElementById('presencePage') == null && document.getElementById('unknownPage') == null) return;
    
    sortDate = (triBadgeage == 'true') ? [0, 'asc'] : [4, 'desc'];
    initTablePresence(sortDate);
	const eventSource = getEventSource();
	if (eventSource == null) return;  
    eventSource.addEventListener('tc', response => {
        var tagCheck = JSON.parse(response.data);
        if (!tagCheck.isBlacklisted) {
            var person = tagCheck.person;
            var guest = tagCheck.guest;
            var sessionId = tagCheck.sessionEpreuve.id;
            var sessionLocationExpected = (tagCheck.sessionLocationExpected != null) ? tagCheck.sessionLocationExpected.id : null;
            var identifiant = "";
            var varUrl = "";
            if (person != null) {
                identifiant = person.eppn;
                varUrl = person.eppn;
            } else if (guest != null) {
                identifiant = guest.email;
                varUrl = "inconnu";
            }
            var photoUrl = emargementContextUrl + "/supervisor/" + varUrl + "/photo";
            var nom = "";
            var prenom = "";
            if (person != null && person.nom != null) {
                nom = person.nom.toUpperCase();
                prenom = person.prenom;
            } else if (guest != null && guest.nom != null) {
                nom = guest.nom.toUpperCase();
                prenom = guest.prenom;
            }
            if (sessionLocationExpected != null) {
                if (tagCheck.tagChecker != null && tagCheck.tagChecker.userApp.eppn == eppnAuth) {
                    var displayedIdentity = sessionLocationExpected + "_displayedIdentity2";
                    var displayedIdentity2 = document.getElementById(displayedIdentity);
                    if (displayedIdentity2) {
                        displayedIdentity2.classList.remove("d-none");
                        var photo = displayedIdentity2.querySelector("img");
                        if (photo) {
                            photo.src = photoUrl;
                            photo.alt = identifiant;
                        }
                        var prenomEl = displayedIdentity2.querySelector('#prenomPresence3');
                        if (prenomEl) prenomEl.textContent = prenom;
                        var nomEl = displayedIdentity2.querySelector('#nomPresence3');
                        if (nomEl) nomEl.textContent = nom;
                        if (person != null && person.numIdentifiant != null) {
                            var numEl = displayedIdentity2.querySelector('#numIdentifiantPresence2');
                            if (numEl) numEl.textContent = 'N° ' + person.numIdentifiant;
                        }
                        const toast = new bootstrap.Toast(displayedIdentity2, { 'delay': 2000 });
                        toast.show();
                    }
                }
            }
            var urlLocation = (sessionLocationExpected != null) ? sessionLocationExpected : $_GET("location");
            var presenceUrl = emargementContextUrl + "/supervisor/presence?sessionEpreuve=" + sessionId +
                "&location=" + urlLocation + "&update=" + tagCheck.id;
            var idBlock = tagCheck.isUnknown ? tagCheck.sessionLocationBadged.id : sessionLocationExpected;
            loadInto(document.getElementById("resultsBlock" + idBlock), presenceUrl).then(function(loaded) {
                if (!loaded) return;
                backToTop();
                if (tagCheck.tagChecker != null && tagCheck.tagChecker.userApp.eppn == eppnAuth) {
                    displayToast();
                }
                initTablePresence(sortDate);
            }).catch(function(error) {
                console.error("Erreur de chargement du bloc de présence :", error);
            });
        }
    }, false);

    eventSource.addEventListener('sl', response => {
        var sl = JSON.parse(response.data);
        setText("sl" + sl.id, sl.nbPresentsSessionLocation);
    }, false);

    eventSource.addEventListener('message', function(e) {
        var splitData = e.data.split("@@");
        var percent = parseFloat(splitData[1]).toFixed(2);
        var bar = document.getElementById("progressBar" + splitData[0]);
        if (bar) {
            bar.style.width = percent + '%';
            bar.textContent = percent + '%';
        }
    });

    eventSource.addEventListener('total', response => {
        var total = response.data;
        var splitData1 = total.split("@@");
        setText("totalPresent" + splitData1[0], splitData1[1]);
    }, false);

    eventSource.addEventListener('customMsg', response => {
        var customMsg = response.data;
        if (customMsg != "") {
            var msg = document.getElementById("customMsg");
            if (msg) {
                msg.classList.remove("d-none");
                msg.classList.add("show");
                setTimeout(function() {
                    msg.classList.add("d-none");
                }, 2000);
            }
        }
    }, false);

    eventSource.addEventListener('tagChecker', response => {
        var tagChecker = JSON.parse(response.data);
        var sessionId = tagChecker.sessionLocation.sessionEpreuve.id;
        var urlLocation = $_GET("location");
        var url = emargementContextUrl + "/supervisor/presence?sessionEpreuve=" + sessionId +
            "&location=" + urlLocation + "&tcer=true&update=" + tagChecker.id;
        loadInto(document.getElementById("resultsBlock" + tagChecker.sessionLocation.id), url).then(function(loaded) {
            if (!loaded) return;
            backToTop();
            displayToast();
            sortDate = (triBadgeage == 'true') ? [0, 'asc'] : [4, 'desc'];
            initTablePresence(sortDate);
        }).catch(function(error) {
            console.error("Erreur de chargement du bloc de présence :", error);
        });
    }, false);
}

// Compteur d'imports ADE (SSE)
function initImportSessionCounter() {
	const eventSource = getEventSource();
    if (document.getElementById('nbImportSession') == null || eventSource == null) return;
    eventSource.addEventListener('nbImportSession', response => {
        var total = response.data;
        setText("nbImportSession", "Imports ADE : " + total);
    }, false);
}

// Scan de QR code par webcam (offcanvas)
function initWebcamScanner() {
    const myOffcanvas = document.getElementById('offcanvasWebcam');
    if (myOffcanvas == null) return;

    myOffcanvas.addEventListener('shown.bs.offcanvas', event => {
        var qrCodeCam = document.getElementById("qrCodeCam");
        if (qrCodeCam != null) {
            startQrScanner(qrCodeCam);
        }
    });
    myOffcanvas.addEventListener('hidden.bs.offcanvas', event => {
        window.location.reload();
    });
}

function startQrScanner(qrCodeCam) {
    var video = document.createElement("video");
    var canvasElement = document.getElementById("canvas");
    var canvas = canvasElement.getContext("2d");
    var loadingMessage = document.getElementById("loadingMessage");

    function drawLine(begin, end, color) {
        canvas.beginPath();
        canvas.moveTo(begin.x, begin.y);
        canvas.lineTo(end.x, end.y);
        canvas.lineWidth = 4;
        canvas.strokeStyle = color;
        canvas.stroke();
    }

    // Use facingMode: environment to attemt to get the front camera on phones
    navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } }).then(function(stream) {
        video.srcObject = stream;
        video.setAttribute("playsinline", true); // required to tell iOS safari we don't want fullscreen
        video.play();
        requestAnimationFrame(tick);
    });
    let isCodeScanned = false;
    function tick() {
        var color;
        loadingMessage.innerText = "⌛ Loading video...";
        if (video.readyState === video.HAVE_ENOUGH_DATA) {
            loadingMessage.hidden = true;
            canvasElement.hidden = false;
            canvasElement.height = video.videoHeight;
            canvasElement.width = video.videoWidth;
            canvas.drawImage(video, 0, 0, canvasElement.width, canvasElement.height);
            var imageData = canvas.getImageData(0, 0, canvasElement.width, canvasElement.height);
            var code = jsQR(imageData.data, imageData.width, imageData.height, {
                inversionAttempts: "dontInvert",
            });
            if (code) {
                if ("true" == qrCodeCam.getAttribute("data-qrcode-isvalid")) {
                    color = "#00FF00";
                } else {
                    color = "#FF3B58";
                }
                drawLine(code.location.topLeftCorner, code.location.topRightCorner, color);
                drawLine(code.location.topRightCorner, code.location.bottomRightCorner, color);
                drawLine(code.location.bottomRightCorner, code.location.bottomLeftCorner, color);
                drawLine(code.location.bottomLeftCorner, code.location.topLeftCorner, color);
            }
            if (!isCodeScanned) {
                if (code) {
                    var value = code.data;
                    var sessionData = qrCodeCam.getAttribute("data-qrcode");
                    if (sessionData != null) {
                        var splitCode = value.split("value=");
                        value = splitCode[1] + "@@@" + sessionData;
                    }
                    var prefix = "";
                    if (qrCodeCam.hasAttribute('data-role')) {
                        prefix = emargementContextUrl + "/";
                    }
                    var locationInput = document.getElementById("location");
                    var valLocation = (locationInput != null) ? locationInput.value : null;
                    updatePresence(prefix + "updatePresents", value, valLocation, qrCodeCam);
                    isCodeScanned = true;
                    console.log("QR Code scanned once.");
                    setTimeout(() => {
                        isCodeScanned = false;
                        qrCodeCam.setAttribute("data-qrcode-isvalid", "false");
                        console.log("Simulated scan. Code scanned only once.");
                    }, 2000);
                } else {
                    isCodeScanned = false; // Reset the flag if no QR code is found
                    qrCodeCam.setAttribute("data-qrcode-isvalid", "false");
                }
            }
        }
        requestAnimationFrame(tick);
    }
    tick();
}


/* ==========================================================================
 * 5. Statistiques
 * ========================================================================== */
const MANAGER_IDS = ['sessionEpreuvesByCampus',
    'presenceByContext', 'sessionEpreuveByYearMonth', 'countTagCheckByYearMonth',
    'countTagChecksByTypeBadgeage', 'countSessionEpreuveByType'];

const SUPERADMIN_IDS = ['sessionEpreuvesByContext', 'countTagChecksByContext', 'countSessionsParMoisByContext',
    'countBadgeagesParMoisByContext', 'countSessionEpreuveByTypeByContext', 'countTagChecksByTypeEmargementByContext',
    'connexionsByBrowser', 'connexionsByOs', 'connexionsByDeviceType'];

async function renderChart(canvasId, baseUrl, { year, param } = {}) {
    const el = document.getElementById(canvasId);
    if (!el) return;

    const params = new URLSearchParams({ type: canvasId });
    if (year) params.set('anneeUniv', year);
    if (param) params.set('param', param);

    const res = await fetch(`${emargementContextUrl}/${baseUrl}/stats/json?${params}`);
    if (!res.ok) return;
    const config = await res.json();
    if (!config.data) return;

    // Aucune donnée : on affiche un message à la place d'un graphique vide
    const hasData = (config.data.datasets || []).some(ds =>
        (ds.data || []).some(v => v !== null && v !== undefined && (typeof v !== 'number' || v > 0)));
    if (!hasData) {
        const msg = document.createElement('div');
        msg.className = 'text-muted text-center fst-italic';
        msg.textContent = el.dataset.emptyMessage || 'Aucune donn\u00E9e pour le moment';
        el.replaceWith(msg);
        return;
    }
    new Chart(el.getContext('2d'), config);
}

function initStatsCharts() {
    const year = document.getElementById('anneeUnivSelect')?.value;

    if (document.getElementById('statsCharts') && year) {
        MANAGER_IDS.forEach(id => renderChart(id, 'manager', { year }));
    }
    if (document.getElementById('statsSuperAdminCharts') && year) {
        const statCtx = document.getElementById('statContextSelect')?.value;
        SUPERADMIN_IDS.forEach(id => renderChart(id, 'superadmin',
            { year, param: id.startsWith('connexions') ? statCtx : undefined }));
    }
}

// Graphique des badgeages d'une session (modale)
function initStatsSessionModal() {
    document.body.addEventListener('click', (e) => {
        const btn = e.target.closest('[id^=modalChartSeBtn]');
        if (!btn) return;

        const sessionId = btn.id.split('-')[1];

        const oldCanvas = document.getElementById('countTagChecksByTimeBadgeage');
        if (oldCanvas) {
            const fresh = document.createElement('canvas');
            fresh.id = 'countTagChecksByTimeBadgeage';
            fresh.style.height = '394px';
            fresh.style.width = '789px';
            fresh.height = 394;
            fresh.width = 789;
            oldCanvas.replaceWith(fresh);
        }

        renderChart('countTagChecksByTimeBadgeage', 'manager', { param: sessionId });
    });

    document.getElementById('modal-chart')?.addEventListener('shown.bs.modal', function(event) {
        const button = event.relatedTarget;
        const title = button ? button.dataset.whatever : null;
        const modalTitle = this.querySelector('.modal-title');
        if (modalTitle && title != null) {
            modalTitle.textContent = title;
        }
    });
}

/* ==========================================================================
 * 6. ADE (arbre Quercus.js, import d'événements, affinage)
 *    Remplace jsTree : le contrôleur /manager/adeCampus/json renvoie toujours
 *    le JSON plat {id, parent, text, state}, converti ici en arbre imbriqué.
 * ========================================================================== */

var adeTree = null; // instance Quercus Treeview (#frmt)

/**
 * Convertit le JSON plat jsTree [{id, parent ("#" = racine), text, state}]
 * en arbre imbriqué Quercus [{id, name, children}].
 * - l'ordre du JSON n'est pas garanti (un enfant peut précéder son parent) : on indexe d'abord
 * - tri alphabétique par niveau (équivalent du plugin "sort" de jsTree)
 * - chaque nœud embarque son chemin (_pathIds / _pathNames) pour éviter de recalculer
 */
function adeToTreeData(flat) {
    var byId = new Map();
    flat.forEach(function(n) {
        byId.set(String(n.id), {
            id: String(n.id),
            name: n.text,
            children: [],
            _parent: String(n.parent),
            _opened: !!(n.state && n.state.opened)
        });
    });

    var roots = [];
    byId.forEach(function(node) {
        if (node._parent === "#") {
            roots.push(node);
        } else {
            var parent = byId.get(node._parent);
            if (parent) {
                parent.children.push(node);
            } else {
                console.warn("Noeud ADE orphelin ignoré :", node.id, node.name);
            }
        }
    });

    var collator = new Intl.Collator('fr', { numeric: true, sensitivity: 'base' });

    (function finalize(list, ancestorIds, ancestorNames) {
        list.sort(function(a, b) { return collator.compare(a.name, b.name); });
        list.forEach(function(node) {
            node._pathIds = ancestorIds.concat(node.id);
            node._pathNames = ancestorNames.concat(node.name);
            if (node.children.length > 0) {
                finalize(node.children, node._pathIds, node._pathNames);
            } else {
                delete node.children; // feuille : pas d'expander
            }
        });
    })(roots, [], []);

    return roots;
}

/**
 * Alimente les champs cachés à partir des nœuds sélectionnés.
 * Règle conservée de la version jsTree (cascade "up") : un nœud est écarté
 * dès qu'un de ses descendants est sélectionné.
 */
function applyAdeSelection(selectedNodes) {
    var ancestorIds = new Set();
    selectedNodes.forEach(function(n) {
        n._pathIds.slice(0, -1).forEach(function(id) { ancestorIds.add(id); });
    });
    var finalNodes = selectedNodes.filter(function(n) { return !ancestorIds.has(n.id); });

    var r = [];               // IDs des nœuds finaux sélectionnés
    var allLibelles = [];     // libellés complets (racine>...>nœud)
    var firstLevelIds = [];   // premier niveau après la racine

    finalNodes.forEach(function(n) {
        r.push(n.id);
        allLibelles.push(n._pathNames.join(">"));
        // [root, b, c, d] => b ; si le nœud est la racine elle-même => root
        firstLevelIds.push(n._pathIds.length > 1 ? n._pathIds[1] : n._pathIds[0]);
    });

    var uniqueFirstLevel = Array.from(new Set(firstLevelIds));

    setFieldValue("idList", r.join(','));
    setFieldValue("idListImport", r.join(','));
    setFieldValue("idListTask", r.join(','));
    setFieldValue("textListTask", allLibelles.join(','));
    setFieldValue("firstLevelIds", uniqueFirstLevel.join(','));
}

function updateJsTree(selectedData, category, idProject) {
    var selectedUrl = emargementContextUrl + "/manager/adeCampus/json?idProject=" + idProject + "&category=" + category + "&fatherId=" + selectedData;
    var request = new XMLHttpRequest();
    request.open('GET', selectedUrl, true);
    request.onload = function() {
        if (request.status >= 200 && request.status < 400) {
            const data = JSON.parse(request.responseText);
            const treeData = adeToTreeData(data);

            document.getElementById("frmt").classList.remove("d-none");
            adeTree.setData(treeData);   // remet la sélection à zéro
            applyAdeSelection([]);       // ...et donc les champs cachés aussi

            // équivalent de state.opened:true de jsTree : on déplie la racine
            if (treeData.length > 0 && treeData[0]._opened) {
                var expander = document.querySelector('#frmt .treeview-expander');
                if (expander) expander.click();
            }
            document.getElementById("spinnerComps").classList.add("d-none");
        }
    };
    request.send();
}

function initJsTree() {
    if (!document.getElementById("frmt")) return;
    adeTree = new Treeview({
        containerId: 'frmt',
        data: [],
        searchEnabled: true,
        searchPlaceholder: 'Rechercher...',
        initiallyExpanded: false,
        multiSelectEnabled: true,
        checkboxSelectionEnabled: true,
        cascadeSelectChildren: false,
        onRenderNode: function(nodeData, wrapper) {
            wrapper.innerHTML = ''; // indispensable avec setData
            var isFolder = nodeData.children && nodeData.children.length > 0;

            var icon = document.createElement('i');
            icon.className = (isFolder ? 'fas fa-folder text-warning' : 'far fa-file text-secondary') + ' me-1';
            wrapper.appendChild(icon);

            var label = document.createElement('span');
            label.classList.add('treeview-node-text'); // nécessaire pour la recherche
            label.textContent = nodeData.name;
            wrapper.appendChild(label);
        },
        onSelectionChange: applyAdeSelection
    });
}

function importEvents(url) {
    var btn = document.getElementById("importBtn");
    if (!btn) return;
    // onclick (et non addEventListener) : remplace l'éventuel handler précédent
    btn.onclick = function(event) {
        event.preventDefault();
        var form = document.getElementById("displayEventsImport");
        var spinner = document.getElementById("spinnerLoad");
        spinner.classList.remove("d-none");

        fetch(url, {
            method: "POST",
            credentials: "same-origin",
            headers: csrfHeaders(),
            body: new URLSearchParams(new FormData(form)) // application/x-www-form-urlencoded
        }).then(function(response) {
            if (!response.ok) throw new Error("HTTP " + response.status);
            document.getElementById("displayEvents").requestSubmit();
        }).catch(function(error) {
            console.log("Error:", error);
        }).finally(function() {
            spinner.classList.add("d-none");
        });
    };
}

// Page ADE : sélection de salles / événements
function initAdeCampus(tableSalles) {
    initJsTree();

    onId("codeSalleSelect", "change", function() {
        document.getElementById("displaySalles").submit();
    });

    onId("displayEvents", "submit", function() {
        document.getElementById("spinnerLoad")?.classList.remove("d-none");
    });

    onId("strDateMin", "change", function() {
        var strDateMin = this.value;
        setFieldValue("strDateMinImport", strDateMin);
        var strDateMax = document.getElementById("strDateMax");
        if (strDateMax && strDateMax.value == "") {
            strDateMax.value = strDateMin;
            setFieldValue("strDateMaxImport", strDateMin);
        }
    });
    onId("strDateMax", "change", function() {
        setFieldValue("strDateMaxImport", this.value);
    });

    const setHiddenComposantes = value => {
        document.querySelectorAll("input[id^=hiddenCodeComposante]").forEach(input => { input.value = value; });
    };
    const clearSalles = () => { if (tableSalles) tableSalles.clear().draw(); };
    const projectId = () => document.getElementById("idProject")?.value;

    onId("codeComposante1", "change", function() {
        const selectedData = this.value;
        setFieldValue("codeFormation", this.value);
        setHiddenComposantes(selectedData);
        if (selectedData == "myEvents") {
            document.getElementById("frmt")?.classList.add("d-none");
        } else {
            if (selectedData != "") {
                document.getElementById("spinnerComps")?.classList.remove("d-none");
                updateJsTree(selectedData, "trainee", projectId());
            }
        }
        clearSalles();
    });
    onId("codeFormation", "change", function() {
        const selectedData = this.value;
        setFieldValue("codeComposante1", "");
        setHiddenComposantes(selectedData);
        if (selectedData == "myEvents") {
            document.getElementById("frmt")?.classList.add("d-none");
        } else {
            if (selectedData != "") {
                document.getElementById("spinnerComps")?.classList.remove("d-none");
                updateJsTree(selectedData, category6, projectId());
            }
        }
        clearSalles();
    });

    //Prevention de la soumission vide
    document.querySelectorAll("form[action*='/manager/adeCampus/importClassrooms']").forEach(function(form) {
        form.addEventListener("submit", function(event) {
            if (document.querySelectorAll('.tableSalles .data-checkbox:checked').length === 0) {
                event.preventDefault(); // Bloque l'envoi
                alert("Veuillez sélectionner au moins une salle à importer.");
            }
        });
    });

    var userEvents = document.getElementById("userEvents") != null;
    displayEvents(emargementContextUrl + (userEvents ? "/supervisor/events/adeCampus" : "/manager/adeCampus/Events"), tableSalles);
    importEvents(emargementContextUrl + (userEvents ? "/supervisor/events/adeCampus/importEvents" : "/manager/adeCampus/importEvents"));
}

const STATE_CLASSES = ["bg-light", "bg-success", "bg-danger", "text-white", "text-dark"];

// Affinage répartition
function displayAffinage(inputs, isTiers) {
    const suffix = isTiers ? "Tiers" : "NotTiers";
    const affinage = document.getElementById(`affinage${suffix}Temps`);
    const tempCapacite = document.getElementById(`tempCapacite${suffix}`);
    const currentCapacite = document.getElementById(`currentCapacite${suffix}`);
    const submitButton = document.getElementById("affinerButton");

    if (!affinage || !currentCapacite) {
        console.warn("Affinage : éléments introuvables pour", suffix, { affinage, currentCapacite });
        return;
    }

    const total = Array.from(inputs).reduce(
        (sum, input) => sum + (parseInt(input.value.replace(/\s/g, ""), 10) || 0),
        0
    );
    const realTotal = total / 2;
    const isValid = realTotal === parseInt(currentCapacite.textContent.trim(), 10);

    affinage.classList.remove(...STATE_CLASSES);
    affinage.classList.add(isValid ? "bg-success" : "bg-danger", "text-white");
    if (submitButton) submitButton.disabled = !isValid;

    if (tempCapacite) tempCapacite.textContent = realTotal;
}

function updateAffinage() {
    const notTiers = document.querySelectorAll('[id^="spinner_false"]');
    if (notTiers.length > 0) displayAffinage(notTiers, false);

    const tiers = document.querySelectorAll('[id^="spinner_true"]');
    if (tiers.length > 0) displayAffinage(tiers, true);
}

function onSpinnerInput(event) {
    const input = event.currentTarget;
    const max = parseInt(input.max, 10);
    const current = parseInt(input.value, 10);

    const percentEl = input.closest("span")?.nextElementSibling;
    if (percentEl) {
        percentEl.textContent = `${Math.round((current * 100) / max)} %`;
    }

    input.classList.toggle("is-valid", current <= max);
    input.classList.toggle("is-invalid", current > max);

    updateAffinage();
}

function onSubmitAffinage() {
    const form = document.getElementById("formAffinage");
    const selectedRadio = document.querySelector('input[name="tagCheckOrder"]:checked');

    if (selectedRadio) {
        // Remplace d'éventuels anciens hidden par la valeur sélectionnée
        form.querySelectorAll('input[type="hidden"][name="tagCheckOrder"]').forEach(el => el.remove());

        const hidden = document.createElement("input");
        hidden.type = "hidden";
        hidden.name = "tagCheckOrder";
        hidden.value = selectedRadio.value;
        form.appendChild(hidden);
    }
    form.submit();
}

function initAffinage() {
	document.querySelectorAll(".affinage").forEach(el => {
	    if (el["bootstrap-input-spinner"]) return; // déjà initialisé
	    new InputSpinner(el);
	    el.addEventListener("input", onSpinnerInput);
	});

    document.getElementById("affinerButton")?.addEventListener("click", onSubmitAffinage);

    document.querySelectorAll('input[type="radio"][name="tagCheckOrder"]').forEach(radio => {
        radio.addEventListener("change", event => {
            const value = event.currentTarget.value;
            document.getElementById("alphaOrderAffinage").value = value;
            document.getElementById("alphaOrderRepartition").value = value;
        });
    });
}

window.initAffinage = initAffinage;

/* ==========================================================================
 * 7. DataTables
 * ========================================================================== */
/* ===== DATATABLES:START ===== */
// DataTables 3.x : plus de plugins de dates (datetime-moment / date-eu), `dom` remplacé par `layout`,
// options communes factorisées. Helpers préfixés "dt" pour éviter les collisions de noms globaux.

const DT_LANG_URL = rootUrl + 'webjars/datatables-plugins/i18n/fr-FR.json';

const DT_DATE_SHORT = 'DD/MM/YY';
const DT_DATE_LONG = 'DD/MM/YYYY';
const DT_DATETIME_SHORT = 'DD/MM/YY HH:mm:ss';
const DT_PRESENCE_FORMATS = [DT_DATETIME_SHORT, 'DD/MM/YY HH:mm', 'HH:mm'];
// Remplace l'ancien type de tri "date-eu" (plugin supprimé) ; adaptez si vos dates ont un autre format
const DT_EU_DATE_FORMATS = [
    'DD/MM/YYYY HH:mm:ss', 'DD/MM/YYYY HH:mm', DT_DATE_LONG,
    DT_DATETIME_SHORT, 'DD/MM/YY HH:mm', DT_DATE_SHORT
];
const DT_PRESENCE_DATE_COLUMN = 4;

const DT_BASE_OPTIONS = {
    responsive: true,
    info: false,
    language: { url: DT_LANG_URL }
};

const DT_NO_SORT_COLUMN = { targets: 'no-sort', orderable: false };

/** Initialise toutes les tables correspondant au sélecteur ; renvoie la première (ou null si aucune). */
function dtInitTable(selector, options = {}) {
    const instances = [...document.querySelectorAll(selector)]
        .map(el => new DataTable(el, { ...DT_BASE_OPTIONS, ...options }));
    return instances[0] ?? null;
}

/**
 * Rendu de colonne date via moment :
 * - tri/type : timestamp numérique
 * - autres : date reformatée avec `output` (ou valeur d'origine si `output` est omis)
 */
function dtMomentRender(formats, { output = null, strict = false } = {}) {
    return function(data, type) {
        if (!data) return '';
        const date = moment(String(data).trim(), formats, strict);
        if (type === 'sort' || type === 'type') {
            return date.isValid() ? date.valueOf() : 0;
        }
        return date.isValid() && output ? date.format(output) : data;
    };
}

const dtDateColumn = (formats, options) => ({
    targets: 'dateItem',
    render: dtMomentRender(formats, options)
});

const dtEscapeHtml = value => String(value ?? '').replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[c]));

/** Colonne de cases à cocher dont la valeur provient de la colonne `valueIndex`. */
const dtCheckboxColumn = (target, valueIndex) => ({
    targets: target,
    orderable: false,
    className: 'select-checkbox',
    render: (data, type, row) => type === 'display'
        ? `<input type="checkbox" class="data-checkbox" name="btSelectItem" value="${dtEscapeHtml(row[valueIndex])}">`
        : ''
});

// ---------- Options communes aux tables d'assiduité ----------
function buildDataTableOptions(customOrder) {
    return {
        order: customOrder ?? [[4, 'desc'], [7, 'asc']],
        columnDefs: [dtDateColumn(DT_DATE_SHORT, { output: DT_DATE_SHORT })],
        pageLength: 100,
        lengthMenu: [10, 25, 50, 100, { label: 'Tous', value: -1 }],
		drawCallback() {
		    const api = this.api();
		    const label = api.table().container().querySelector('.dt-length label');
		    if (!label) return;
		    let total = label.querySelector('.dt-total-lignes');
		    if (!total) {
		        label.classList.add('d-inline-flex', 'align-items-center', 'gap-1', 'text-nowrap', 'mb-0');
		        total = document.createElement('span');
		        total.className = 'dt-total-lignes';
		        label.append(total);
		    }
		    total.textContent = `sur ${api.page.info().recordsDisplay} lignes`;
		},
		layout: {
		    topStart: ['search', 'pageLength', 'paging'],
		    topEnd: [{
		        buttons: [{
		            extend: 'csv',
		            className: 'btn btn-success btn-sm ms-2',
		            title: 'assiduite',
		            charset: 'utf-8',
		            bom: true,
		            exportOptions: {
		                orthogonal: 'filter',
		                columns: ':not(.exclude)'
		            }
		        }]
		    }],
		    bottomStart: null,
		    bottomEnd: null
		}
    };
}

// ---------- Table de présence ----------
function initTablePresence(sortDate) {
    const table = dtInitTable('#tablePresence', {
        paging: false,
        order: [sortDate],
        columnDefs: [dtDateColumn(DT_PRESENCE_FORMATS, { output: DT_DATETIME_SHORT, strict: true })],
        drawCallback() {
            const hasData = this.api().rows().count() > 0;
            const search = document.querySelector('#tablePresence_wrapper .dt-search');
            if (search) search.style.display = hasData ? '' : 'none';
        }
    });
    if (!table) return;

    // Les lignes prioritaires restent en haut, triées chronologiquement.
    table.on('draw.dt', () => {
        const body = document.querySelector('#tablePresence tbody');
        const rows = [...body.querySelectorAll('tr.priority')];
        if (!rows.length) return;

        const sign = (table.order()[0]?.[1] ?? 'asc') === 'asc' ? 1 : -1;
        const timeOf = row => {
            const text = (row.cells[DT_PRESENCE_DATE_COLUMN]?.textContent ?? '').trim();
            const date = moment(text, DT_PRESENCE_FORMATS, true);
            return date.isValid() ? date.valueOf() : 0;
        };

        const sorted = rows
            .map(row => ({ row, time: timeOf(row) }))
            .sort((a, b) => sign * (a.time - b.time))
            .map(({ row }) => row);

        body.prepend(...sorted);
    });
}

// ---------- Liste des événements (chargée en AJAX) ----------
const dtEventsTableOptions = () => ({
    columnDefs: [
        dtCheckboxColumn(1, 2),
        dtDateColumn(DT_EU_DATE_FORMATS),
        { targets: 0, className: 'dtr-control', orderable: false }
    ],
    select: { style: 'multi' },
    order: [[6, 'desc']],
    responsive: { details: { type: 'column' } }
});

function displayEvents(url, table = null) {
    let eventsTable = table;
    const form = document.getElementById('displayEvents');
    if (!form) return;

    // Écouteur natif : importEvents() déclenche form.requestSubmit(), qui émet bien l'événement `submit`.
    form.addEventListener('submit', async function(event) {
        event.preventDefault();
        const params = new URLSearchParams(new FormData(this));
        const target = url + (url.includes('?') ? '&' : '?') + params;

        try {
            const response = await fetch(target);
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const html = await response.text();

            eventsTable?.destroy();
            document.getElementById('tableEvents').innerHTML = html;
            eventsTable = dtInitTable('.tableFoo', dtEventsTableOptions());
        } catch (error) {
            console.error('Erreur de chargement des événements :', error);
        } finally {
            document.getElementById('spinnerLoad')?.classList.add('d-none');
        }
    });
}

// ---------- Filtres déroulants de la table des absences ----------
const DT_ABSENCE_FILTERS = [
    { column: 3 },
    { column: 4 },
    { column: 5, exact: true } // correspondance stricte : "JUSTIFIE" ≠ "INJUSTIFIE"
];

function dtSetupAbsenceFilters() {
    const api = this.api();
    const searchBox = api.table().container().querySelector('.dt-search');
    if (!searchBox) return;
    const searchInput = searchBox.querySelector('input');

    const filters = document.createElement('div');
    filters.className = 'd-flex gap-2';

    DT_ABSENCE_FILTERS.forEach(({ column: index, exact }) => {
        const column = api.column(index);
        const select = document.createElement('select');
        select.className = 'form-control form-select w-auto';
        select.add(new Option(column.header().textContent.trim(), ''));

        const values = new Set(column.data().toArray().map(d => stripHTMLTagsUsingDOM(d)));
        [...values].sort().forEach(value => select.add(new Option(value)));

        select.addEventListener('change', () => {
            const value = DataTable.util.escapeRegex(select.value);
            column.search(value && exact ? `^${value}$` : value, true, false).draw();
        });
        filters.appendChild(select);
    });

    const searchWrapper = document.createElement('div');
    searchWrapper.className = 'ms-auto';
    if (searchInput) searchWrapper.appendChild(searchInput);

    searchBox.classList.add('d-flex', 'justify-content-between', 'align-items-center', 'w-100');
    searchBox.replaceChildren(filters, searchWrapper);
}

// ---------- Initialisation des tables de la page ; renvoie la table des salles (ou null) ----------
function initDataTables() {
    // Assiduité
    dtInitTable('table.assiduite', buildDataTableOptions([[4, 'desc'], [6, 'asc']]));
    dtInitTable('table.assiduite2', buildDataTableOptions([[6, 'desc'], [0, 'asc']]));
    dtInitTable('table.assiduite3', buildDataTableOptions([[0, 'asc'], [1, 'asc']]));

    // Tâches / nettoyage / sessions HTTP
    dtInitTable('.tableTasks', {
        columnDefs: [dtDateColumn(DT_DATE_LONG, { output: DT_DATE_LONG }), DT_NO_SORT_COLUMN]
    });
    dtInitTable('.tableCleanup', {
        columnDefs: [dtDateColumn(DT_DATE_SHORT, { output: DT_DATE_SHORT }), DT_NO_SORT_COLUMN]
    });
    dtInitTable('#tableSessionsHttp', {
        columnDefs: [dtDateColumn(DT_DATETIME_SHORT, { output: DT_DATETIME_SHORT }), DT_NO_SORT_COLUMN]
    });

    // Absences
    dtInitTable('.tableAbsence', {
        info: true,
        columnDefs: [dtDateColumn(DT_DATE_SHORT, { output: DT_DATE_SHORT }), DT_NO_SORT_COLUMN],
        initComplete: dtSetupAbsenceFilters
    });

    // Salles
    return dtInitTable('.tableSalles', {
        columnDefs: [dtCheckboxColumn(0, 1), dtDateColumn(DT_EU_DATE_FORMATS)]
    });
}

// ---------- Cases à cocher des tables Salles et Événements ----------
// Une seule délégation pour toute la page : les tables .tableFoo sont recréées à chaque recherche.
const DT_CHECKBOX_TABLES = '.tableSalles, .tableFoo';

function initCheckboxSelection() {
    document.addEventListener('change', event => {
        const target = event.target;
        if (!(target instanceof HTMLInputElement)) return;

        if (target.id === 'checkAll') {
            document.querySelectorAll(DT_CHECKBOX_TABLES.split(',').map(s => `${s.trim()} .data-checkbox`).join(','))
                .forEach(box => { box.checked = target.checked; });
        } else if (target.classList.contains('data-checkbox')) {
            const table = target.closest(DT_CHECKBOX_TABLES);
            const checkAll = document.getElementById('checkAll');
            if (table && checkAll) {
                checkAll.checked = [...table.querySelectorAll('.data-checkbox')].every(box => box.checked);
            }
        }
    });
}
/* ===== DATATABLES:END ===== */


/* ==========================================================================
 * 8. Initialisation (DOMContentLoaded)
 * ========================================================================== */

// Assiduité : filtres, période, recherche
function initAssiduite() {

    // Recherche étudiant
    document.querySelectorAll('.searchEtu').forEach(el => {
        el.addEventListener('click', function() {
            document.getElementById('searchField').value =
                this.textContent.trim();
        });
    });

    // Sélection des sessions
    checkAll();

    // Sélecteur de période
    const rangeInput = document.getElementById('reportrange');
    const datesRange = document.getElementById('datesRange');

    if (rangeInput && datesRange) {

        const dates = datesRange.value
            ? datesRange.value.split('@')
            : [];

        const start = dates.length === 2
            ? moment(dates[0], 'YYYY-MM-DD')
            : moment();

        const end = dates.length === 2
            ? moment(dates[1], 'YYYY-MM-DD')
            : moment();

        // Format affiché dans le champ
        const formatDisplay = (start, end) =>
            start.format('DD/MM/YY') + ' - ' +
            end.format('DD/MM/YY');

        // Affichage initial
        rangeInput.value = formatDisplay(start, end);

        new DateRangePicker(rangeInput, {

            startDate: start,
            endDate: end,

            autoUpdateInput: false,
            linkedCalendars: true,
            opens: 'left',
            drops: 'down',

            ranges: {
                "Aujourd'hui": [
                    moment(),
                    moment()
                ],
                "Hier": [
                    moment().subtract(1, 'days'),
                    moment().subtract(1, 'days')
                ],
                "Cette semaine": [
                    moment().startOf('isoWeek'),
                    moment().endOf('isoWeek')
                ],
                "Mois courant": [
                    moment().startOf('month'),
                    moment().endOf('month')
                ],
                "Mois dernier": [
                    moment().subtract(1, 'month').startOf('month'),
                    moment().subtract(1, 'month').endOf('month')
                ],
                "Année universitaire": [
                    moment().month(8).startOf('month')
                        .subtract(moment().month() < 8 ? 1 : 0, 'year'),
                    moment().month(7).endOf('month')
                        .add(moment().month() >= 8 ? 1 : 0, 'year')
                ]
            },

            locale: {
                format: 'DD-MM-YYYY',
                separator: ' - ',
                applyLabel: 'Valider',
                cancelLabel: 'Annuler',
                customRangeLabel: 'Dates personnalisées',
                daysOfWeek: ['Di', 'Lu', 'Ma', 'Me', 'Je', 'Ve', 'Sa'],
                monthNames: [
                    'Janvier', 'Février', 'Mars', 'Avril',
                    'Mai', 'Juin', 'Juillet', 'Août',
                    'Septembre', 'Octobre', 'Novembre', 'Décembre'
                ],
                firstDay: 1
            }

        }, function(start, end) {

            // Mise à jour de l'affichage
            rangeInput.value = formatDisplay(start, end);

            // Format transmis au contrôleur Spring
            datesRange.value =
                start.format('YYYY-MM-DD') + '@' +
                end.format('YYYY-MM-DD');

            document.getElementById('formSearch').requestSubmit();
        });
    }

    // Soumission automatique des filtres
    document.querySelectorAll('.assiduiteControl').forEach(el => {
        el.addEventListener('change', function() {
            document.getElementById('formSearch').requestSubmit();
        });
    });

    // Réinitialisation de la recherche
    const searchInput = document.getElementById('searchAssiduite');

    if (searchInput) {
        searchInput.addEventListener('focus', function() {
            if (this.value !== '') {
                this.value = '';

                document.getElementById('searchField').value = '';
                document.getElementById('searchValue').value = '';
            }
        });
    }

    // Page assiduité
    if (document.getElementById('assiduitePage')) {

        ['groupe', 'sessionEpreuve'].forEach(id => {
            const select = document.getElementById(id);

            if (select) {
                new SlimSelect({ select: select });
            }
        });

        const searchUrl = document.getElementById('searchUrl');
        const searchUrl2 = document.getElementById('searchUrl2');
        const searchUrl3 = document.getElementById('searchUrl3');

        if (searchUrl) {
            searchUrl.value = window.location.search;
        }

        if (searchUrl2) {
            searchUrl2.value = window.location.search;
        }

        if (searchUrl3) {
            searchUrl3.value = window.location.search;
        }

        const transfertModal = document.getElementById("transfertAssiduiteModal");
        const transfertForm = document.getElementById("transfertForm");

        if (transfertModal && transfertForm) {
        
            const refreshTransfertModal = function() {
                const noSelection = document.getElementById("checkedValues3").value === "";
                const isAdd = document.getElementById("actionTransfertAdd").checked;
                const isManual = document.getElementById("actionTransfertManual").checked;
                
                document.getElementById("transfertNoSelection").classList.toggle("d-none", !noSelection);
            
                const tagSelect = document.getElementById("tagTransfertSelect");
                const manualSelect = document.getElementById("tagTransfertManualSelect");
                
                document.getElementById("transfertDestBlock").classList.toggle("d-none", isManual);
                document.getElementById("transfertManualBlock").classList.toggle("d-none", !isManual);
                
                tagSelect.disabled = isManual;
                manualSelect.disabled = !isManual;
                tagSelect.required = isAdd;
                manualSelect.required = isManual;
            
                if (!isManual) {
                    const mode = isAdd ? "labelAdd" : "labelCancel";
                    const label = document.getElementById("tagTransfertLabel");
                    const emptyOption = document.getElementById("tagTransfertEmptyOption");
                    
                    label.textContent = label.dataset[mode];
                    emptyOption.textContent = emptyOption.dataset[mode];
                }
                
                transfertForm.action = isManual ? transfertForm.dataset.manualAction
                    : (isAdd ? transfertForm.dataset.addAction : transfertForm.dataset.cancelAction);
                    
                document.getElementById("transfertSubmit").disabled = noSelection;
            };
    
            transfertModal.addEventListener("show.bs.modal", refreshTransfertModal);
            transfertForm.addEventListener("change", refreshTransfertModal);
        }
    }
}

// Formulaires de recherche de sessions
function initSessionSearch() {
    if (document.getElementById("sessionSearch") != null) {
        document.querySelectorAll("#formSearch select").forEach(function(select) {
            select.addEventListener("change", function() {
                setFieldValue("searchBox", "");
                document.getElementById("formSearch").submit();
            });
        });
    }
}

// Option "inclure le logo"
function initIncludeLogo() {
    updateHidden();
    onId('includeLogo', 'change', updateHidden);
}

document.addEventListener('DOMContentLoaded', function() {
    // Statistiques et modales
    initStatsCharts();
    showInitialModals();
    initStatsSessionModal();

    // Formulaires et éditeurs
    initCaseSelection();
    initConvocationEditors();
    initDelegatedClicks();
    initConfigForm();
    initImportForms();
    initHelpForm();
    initCommunicationPdf();
    initCreateTagCheckForm();
    initAbsenceEtudiantForm();
    initPersonFormationType();
	initPersonIdentifiantLock();
    initDuplicateSessions();
    initIncludeLogo();
    initSessionSearch();
    initPersonStatusLock();

    // Navigation, calendrier, pagination
    initCalendars();
    initPaginationAll();
    initNavigationSelects();
    initSessionListActive();

    // SlimSelect
    initPageSlimSelects();
    initSlimSelects();
    initProxy();

    // Présence
    initPresencePage();
    initWebcamScanner();
    initQrCodeDisplay();
	initQrFullscreen();	
    initDeleteTagCheck();
    displayToast();

    // Fichiers, cases à cocher, répartition
    initializeFileInput(document.querySelector('#files'));
    initNotUsedSelection();
    initAffinage();

    // ADE + DataTables
    initImportSessionCounter();
    var tableSalles = initDataTables();
    initCheckboxSelection();
    initAdeCampus(tableSalles);

    // Assiduité, plugins, autocomplete
    initAssiduite();
    initBootstrapAndPlugins();
    setupModal('absenceTagCheckModal', [
        { attr: 'data-bs-tcid', elementId: 'tcIdAbsence' },
        { attr: 'data-bs-nom', elementId: 'nomAbsence' }
    ]);
    setupModal('commentTagCheckModal', [
        { attr: 'data-bs-tcid', elementId: 'tcIdComment' },
        { attr: 'data-bs-nom', elementId: 'nomComment' },
        { attr: 'data-bs-comment', elementId: 'tcComment' }
    ]);
    initAutocomplete();
});

/* ==========================================================================
 * 9. Écouteurs HTMX
 * ========================================================================== */

//absences dans assiduité
document.addEventListener('htmx:afterSwap', function(event) {

    if (document.getElementById("motifAbsence") != null) {
        if (event.detail.target.id !== "searchResults" && document.getElementById("motifAbsence") && document.getElementById("createAbsence") == null) {
            setTimeout(() => {
                if (slimSelectInstance) {
                    slimSelectInstance.destroy();
                }
                slimSelectInstance = new SlimSelect({ select: '#motifAbsence' });
            }, 100);
        }
    }
    if (document.getElementById("blackListGroupe") != null) {
        if (event.target.id === "modal-content") {
            new SlimSelect({
                select: '#blackListGroupe'
            });

            let fileInput = document.querySelector('#files');
            if (fileInput) {
                initializeFileInput(fileInput);
            }
        }
    }
    if (event.target.querySelector('select.slimSelectClass')) {
        initSlimSelects();
    }
    initExtractionSelects();

    //liste sessions
    const match = window.location.pathname.match(/\/([^/]+)\/sessionEpreuve\/(\d+)/);
    if (!match) return;

    const sessionType = match[1]; // ex: sessionLocation
    const id = match[2];
    document.querySelectorAll('.session-item')
        .forEach(el => {
            const isMatch =
                el.dataset.sessionEpreuveId === id &&
                el.dataset.sessionType === sessionType;

            el.classList.toggle('active', isMatch);
        });
});

document.addEventListener("htmx:afterRequest", function(event) {
    if (document.getElementById("presencePage")) {
        let locationSelect = document.getElementById("location");
        if (locationSelect != null) {
            if (locationSelect.children.length > 1) {
                locationSelect.removeAttribute("disabled");
            } else {
                locationSelect.setAttribute("disabled", "true");
            }
        }
    }
});