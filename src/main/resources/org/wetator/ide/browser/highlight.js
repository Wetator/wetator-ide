// Marks the controls used by the last command. The selectors are part of the url; this works without the resources
// that are only copied to the output directory if a xsl template is configured.
(function() {
  var selectors = new URLSearchParams(window.location.search).getAll('highlight');
  var first = null;
  selectors.forEach(function(selector) {
    var element = null;
    try {
      element = selector ? document.querySelector(selector) : null;
    } catch (e) {
      // not a valid selector
    }
    if (element) {
      element.style.outline = '3px solid #E65212';
      element.style.outlineOffset = '2px';
      first = first || element;
    }
  });
  if (first) {
    first.scrollIntoView({ block: 'center' });
  }
})();
