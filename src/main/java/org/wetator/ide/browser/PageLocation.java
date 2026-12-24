/*
 * Copyright (c) 2008-2026 wetator.org
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */


package org.wetator.ide.browser;

import java.io.File;
import java.net.URI;
import java.util.Objects;

/**
 * A page stored by the engine together with the controls to highlight.
 *
 * @author rbri
 */
public final class PageLocation {

  private final File file;
  private final String query;

  /**
   * The constructor.
   *
   * @param aFile the stored page
   * @param aQuery the query part of the url as provided by the engine (highlight=...); may be empty
   */
  public PageLocation(final File aFile, final String aQuery) {
    file = aFile;
    query = aQuery;
  }

  /**
   * @param anUrl the url
   * @return the location or null if this is not the url of a local file
   */
  public static PageLocation fromUrl(final String anUrl) {
    try {
      final String tmpUrl = withoutFragment(anUrl);
      final int tmpQuery = tmpUrl.indexOf('?');
      final File tmpFile = new File(URI.create(tmpQuery < 0 ? tmpUrl : tmpUrl.substring(0, tmpQuery)));
      return new PageLocation(tmpFile, tmpQuery < 0 ? "" : tmpUrl.substring(tmpQuery + 1));
    } catch (final IllegalArgumentException e) {
      return null;
    }
  }

  private static String withoutFragment(final String anUrl) {
    final int tmpFragment = anUrl.indexOf('#');
    return tmpFragment < 0 ? anUrl : anUrl.substring(0, tmpFragment);
  }

  /**
   * @return the stored page
   */
  public File getFile() {
    return file;
  }

  /**
   * @return the url
   */
  public String toUrl() {
    final String tmpUrl = file.toURI().toString();
    return query.isEmpty() ? tmpUrl : tmpUrl + "?" + query;
  }

  @Override
  public int hashCode() {
    return Objects.hash(file, query);
  }

  @Override
  public boolean equals(final Object anObject) {
    if (!(anObject instanceof PageLocation)) {
      return false;
    }
    final PageLocation tmpOther = (PageLocation) anObject;
    return file.equals(tmpOther.file) && query.equals(tmpOther.query);
  }
}
